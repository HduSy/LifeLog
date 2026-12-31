#!/usr/bin/env python3
"""LifeLog end-to-end test on a real Android device.

The test drives the installed release app through ADB + UIAutomator. It does
not need a debuggable build and exercises the same package users install.

Usage:
    python3 scripts/device_e2e.py --apk dist/LifeLog-1.0.0.apk
    ANDROID_SERIAL=10968454 python3 scripts/device_e2e.py

Prerequisites: adb, an unlocked device with USB debugging enabled, and the
APK already signed with the same key as any installed LifeLog build.
"""

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from dataclasses import asdict, dataclass
from datetime import datetime, timezone, timedelta
from pathlib import Path
from typing import Callable, List, Optional, Tuple

PKG = "com.lifelog.app"
ACTIVITY = ".MainActivity"


class TestFailure(RuntimeError):
    pass


@dataclass
class Node:
    text: str
    desc: str
    package: str
    bounds: Tuple[int, int, int, int]

    @property
    def center(self) -> Tuple[int, int]:
        x1, y1, x2, y2 = self.bounds
        return (x1 + x2) // 2, (y1 + y2) // 2

    @property
    def area(self) -> int:
        x1, y1, x2, y2 = self.bounds
        return max(0, x2 - x1) * max(0, y2 - y1)


class Device:
    def __init__(self, serial: str, adb: str = "adb"):
        self.serial = serial
        self.adb = adb
        self.width, self.height = self._screen_size()
        self._last_xml: Optional[str] = None

    # ------------------------------------------------------------- adb basics
    def raw(self, *args: str, timeout: int = 30) -> subprocess.CompletedProcess:
        return subprocess.run(
            [self.adb, "-s", self.serial, *args],
            stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=timeout,
        )

    def run(self, *args: str, timeout: int = 30, check: bool = True) -> str:
        proc = self.raw(*args, timeout=timeout)
        text = (proc.stdout + proc.stderr).decode("utf-8", errors="replace")
        if check and proc.returncode != 0:
            raise TestFailure("adb %s failed: %s" % (" ".join(args), text.strip()))
        return text

    def shell(self, *args: str, timeout: int = 30, check: bool = True) -> str:
        return self.run("shell", *args, timeout=timeout, check=check)

    def shell_text(self, command: str, timeout: int = 30, check: bool = True) -> str:
        return self.shell(command, timeout=timeout, check=check)

    def _screen_size(self) -> Tuple[int, int]:
        out = self.shell_text("wm size", check=False)
        match = re.search(r"Physical size:\s*(\d+)x(\d+)", out)
        if not match:
            raise TestFailure("cannot determine screen size from: %s" % out.strip())
        return int(match.group(1)), int(match.group(2))

    def prop(self, name: str) -> str:
        return self.shell("getprop", name).strip()

    # --------------------------------------------------------------- lifecycle
    def install(self, apk: Path) -> None:
        print("Installing %s ..." % apk)
        out = self.run("install", "-r", str(apk), timeout=240)
        if "Success" not in out:
            raise TestFailure("install failed: %s" % out.strip())

    def reset_and_start(self) -> None:
        self.shell("am", "force-stop", PKG, check=False)
        self.shell("pm", "clear", PKG)
        self.shell("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)
        self.shell("input", "keyevent", "224", check=False)
        self.shell_text("wm dismiss-keyguard", check=False)
        self.shell("am", "start", "-W", "-n", "%s/%s" % (PKG, ACTIVITY))
        self.wait_text("今日已记录", timeout=20)
        time.sleep(1.0)

    # -------------------------------------------------------------- ui reading
    def dump_nodes(self) -> List[Node]:
        for _ in range(3):
            self.shell_text("uiautomator dump /sdcard/lifelog-window.xml", check=False, timeout=20)
            xml = (self.raw("exec-out", "cat", "/sdcard/lifelog-window.xml", timeout=20).stdout).decode("utf-8", errors="replace")
            self._last_xml = xml
            try:
                root = ET.fromstring(xml)
                break
            except ET.ParseError:
                time.sleep(0.5)
        else:
            raise TestFailure("could not read a valid UI hierarchy")
        nodes: List[Node] = []
        for element in root.iter("node"):
            bounds_text = element.attrib.get("bounds", "")
            match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds_text)
            if not match:
                continue
            bounds = tuple(int(value) for value in match.groups())
            nodes.append(Node(
                text=element.attrib.get("text", ""),
                desc=element.attrib.get("content-desc", ""),
                package=element.attrib.get("package", ""),
                bounds=bounds,
            ))
        return nodes

    def find_text(self, text: str, nodes: List[Node]) -> List[Node]:
        return [node for node in nodes if node.text == text and node.package == PKG]

    def find_desc(self, desc: str, nodes: List[Node]) -> List[Node]:
        return [node for node in nodes if node.desc == desc and node.package == PKG]

    def wait_text(self, text: str, timeout: float = 8, contains: bool = False) -> Node:
        deadline = time.time() + timeout
        while time.time() < deadline:
            nodes = self.dump_nodes()
            matches = [n for n in nodes if n.package == PKG and (text in n.text if contains else n.text == text)]
            if matches:
                return matches[0]
            time.sleep(0.4)
        raise TestFailure("text not found: %r" % text)

    def wait_desc(self, desc: str, timeout: float = 8) -> Node:
        deadline = time.time() + timeout
        while time.time() < deadline:
            matches = self.find_desc(desc, self.dump_nodes())
            if matches:
                return matches[0]
            time.sleep(0.4)
        raise TestFailure("content description not found: %r" % desc)

    def tap(self, node: Node) -> None:
        x, y = node.center
        self.shell("input", "tap", str(x), str(y))
        time.sleep(0.6)

    def tap_text(self, text: str, index: int = 0, scroll: int = 0, timeout: float = 6) -> Node:
        for attempt in range(scroll + 1):
            deadline = time.time() + (timeout if attempt == 0 else 1.5)
            while time.time() < deadline:
                matches = self.find_text(text, self.dump_nodes())
                if len(matches) > index:
                    self.tap(matches[index])
                    return matches[index]
                time.sleep(0.35)
            if attempt < scroll:
                self.swipe_up()
        raise TestFailure("text not clickable: %r" % text)

    def tap_desc(self, desc: str, timeout: float = 6) -> Node:
        node = self.wait_desc(desc, timeout)
        self.tap(node)
        return node

    def allow_notification_prompt(self) -> bool:
        """Accept the Android 13+ notification prompt if it appears over the app."""
        for node in self.dump_nodes():
            if node.package != PKG and node.text in ("始终允许", "允许"):
                self.tap(node)
                return True
        return False

    def tap_bottom_tab(self, label: str) -> None:
        nodes = self.dump_nodes()
        candidates = [
            node for node in nodes
            if node.package == PKG and (node.text == label or node.desc == label)
            and node.bounds[1] > self.height * 0.78
        ]
        if not candidates:
            raise TestFailure("bottom tab not found: %r" % label)
        self.tap(max(candidates, key=lambda node: node.area))

    def swipe_up(self) -> None:
        self.shell("input", "swipe", str(self.width // 2), str(int(self.height * 0.72)),
                   str(self.width // 2), str(int(self.height * 0.34)), "280")
        time.sleep(0.6)

    def swipe_down(self) -> None:
        self.shell("input", "swipe", str(self.width // 2), str(int(self.height * 0.36)),
                   str(self.width // 2), str(int(self.height * 0.76)), "280")
        time.sleep(0.6)

    def scroll_until_text(self, text: str, max_swipes: int = 5) -> Node:
        for _ in range(max_swipes + 1):
            matches = self.find_text(text, self.dump_nodes())
            if matches:
                return matches[0]
            self.swipe_up()
        raise TestFailure("could not scroll to text: %r" % text)

    def scroll_to_top(self, max_swipes: int = 6) -> None:
        for _ in range(max_swipes):
            nodes = self.dump_nodes()
            if self.find_text("今日已记录", nodes) or self.find_text("活动", nodes) and self.find_desc("设置", nodes):
                return
            self.swipe_down()

    def press_back(self) -> None:
        self.shell("input", "keyevent", "4")
        time.sleep(0.8)

    def type_text(self, text: str) -> None:
        self.shell("input", "text", text)
        time.sleep(0.8)

    # ------------------------------------------------------ service/notification
    def service_active(self) -> bool:
        out = self.shell_text("dumpsys activity services %s" % PKG, check=False)
        return "isForeground=true" in out

    def app_notification_blocks(self) -> List[str]:
        out = self.shell_text("dumpsys notification --noredact", check=False)
        blocks: List[List[str]] = []
        current: Optional[List[str]] = None
        for line in out.splitlines():
            if line.strip().startswith("NotificationRecord("):
                if current:
                    blocks.append(current)
                current = [line]
            elif current is not None:
                current.append(line)
        if current:
            blocks.append(current)
        return ["\n".join(block) for block in blocks if "pkg=%s" % PKG in block[0]]

    def wait_notification(self, contains: str, timeout: float = 8) -> str:
        deadline = time.time() + timeout
        while time.time() < deadline:
            for block in self.app_notification_blocks():
                if contains in block:
                    return block
            time.sleep(0.4)
        raise TestFailure("notification did not contain %r" % contains)

    def wait_no_service(self, timeout: float = 8) -> None:
        deadline = time.time() + timeout
        while time.time() < deadline:
            if not self.service_active():
                return
            time.sleep(0.3)
        raise TestFailure("timer service is still running")

    # ---------------------------------------------------------------- artifacts
    def screenshot(self, path: Path) -> None:
        proc = self.raw("exec-out", "screencap", "-p", timeout=30)
        data = proc.stdout
        marker = b"\x89PNG\r\n\x1a\n"
        position = data.find(marker)
        if position >= 0:
            path.write_bytes(data[position:])


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for block in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def resolve_serial(preferred: Optional[str]) -> str:
    adb = os.environ.get("ADB", "adb")
    if preferred:
        return preferred
    env_serial = os.environ.get("ANDROID_SERIAL")
    if env_serial:
        return env_serial
    proc = subprocess.run([adb, "devices"], stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=20)
    serials = []
    for line in proc.stdout.decode("utf-8", errors="replace").splitlines():
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device":
            serials.append(parts[0])
    physical = [serial for serial in serials if not serial.startswith("emulator-")]
    if physical:
        return physical[0]
    if serials:
        return serials[0]
    raise TestFailure("no authorized Android device found; unlock the phone and accept the USB debugging prompt")


class Runner:
    def __init__(self, device: Device, report_path: Path, screenshots_dir: Path):
        self.device = device
        self.report_path = report_path
        self.screenshots_dir = screenshots_dir
        self.steps: List[dict] = []
        self.started_at = datetime.now(timezone.utc)

    def step(self, name: str, action: Callable[[], None]) -> None:
        started = time.time()
        print("• %s ... " % name, end="", flush=True)
        try:
            action()
        except Exception as exc:
            elapsed = round(time.time() - started, 1)
            self.steps.append({"name": name, "status": "failed", "seconds": elapsed, "error": str(exc)})
            print("FAIL (%.1fs)" % elapsed)
            raise
        elapsed = round(time.time() - started, 1)
        self.steps.append({"name": name, "status": "passed", "seconds": elapsed})
        print("PASS (%.1fs)" % elapsed)

    def run(self, action: Callable[[], None]) -> None:
        try:
            action()
        finally:
            self.write_report()

    def write_report(self) -> None:
        finished = datetime.now(timezone.utc)
        report = {
            "suite": "LifeLog real-device end-to-end",
            "package": PKG,
            "device": {
                "serial": self.device.serial,
                "manufacturer": self.device.prop("ro.product.manufacturer"),
                "model": self.device.prop("ro.product.model"),
                "android": self.device.prop("ro.build.version.release"),
                "sdk": self.device.prop("ro.build.version.sdk"),
                "abi": self.device.prop("ro.product.cpu.abi"),
                "resolution": "%dx%d" % (self.device.width, self.device.height),
            },
            "startedAt": self.started_at.isoformat(),
            "finishedAt": finished.isoformat(),
            "durationSeconds": round((finished - self.started_at).total_seconds(), 1),
            "result": "failed" if any(step["status"] != "passed" for step in self.steps) else "passed",
            "steps": self.steps,
        }
        self.report_path.parent.mkdir(parents=True, exist_ok=True)
        self.report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    def save_failure_artifacts(self, label: str) -> None:
        self.screenshots_dir.mkdir(parents=True, exist_ok=True)
        stamp = datetime.now().strftime("%Y%m%d-%H%M%S")
        self.device.screenshot(self.screenshots_dir / ("failure-%s-%s.png" % (label, stamp)))
        if self.device._last_xml:
            (self.screenshots_dir / ("failure-%s-%s.xml" % (label, stamp))).write_text(self.device._last_xml, encoding="utf-8")


def build_flow(device: Device, runner: Runner) -> Callable[[], None]:
    def assert_fresh_home() -> None:
        device.wait_text("今日已记录", 10)
        device.wait_text("开始一项活动", 8)
        if device.service_active():
            raise TestFailure("timer service should not be active on a fresh install")

    def open_timer() -> None:
        # The first tap after a fresh install is occasionally consumed by the
        # Launcher / MIUI while the new task is still settling. Retry once if
        # the timer screen has not opened yet.
        for attempt in range(2):
            device.tap_text("阅读", index=0)
            try:
                device.wait_text("秒表", 4)
                device.tap_text("秒表")
                device.wait_text("开始计时", 3)
                device.wait_text("不设终点，专注当下。", 8)
                return
            except TestFailure:
                if attempt == 1:
                    raise
                time.sleep(1.0)

    def start_stopwatch() -> None:
        device.tap_text("开始计时")
        device.allow_notification_prompt()
        device.wait_desc("暂停", 6)
        deadline = time.time() + 8
        while time.time() < deadline and not device.service_active():
            time.sleep(0.25)
        if not device.service_active():
            raise TestFailure("foreground timer service did not start")
        device.wait_notification("秒表 · ", 8)

    def choose_mood_and_focus() -> None:
        device.tap_text("心情")
        device.wait_text("此刻的心情", 8)
        device.tap_text("开心")
        device.wait_text("心情 · 开心", 8)
        device.tap_text("专注")
        device.wait_desc("专注模式", 8)
        device.press_back()
        device.wait_text("心情 · 开心", 8)

    def pause_and_resume() -> None:
        device.tap_desc("暂停")
        device.wait_desc("继续", 6)
        device.wait_notification("已暂停 · ", 8)
        device.tap_desc("继续")
        device.wait_desc("暂停", 6)
        device.wait_notification("秒表 · ", 8)

    def leave_and_finish() -> None:
        device.press_back()
        device.wait_text("查看计时", 8)
        device.tap_desc("结束计时")
        device.wait_no_service(10)
        device.wait_text("1 条记录", 10)

    def add_manual_log() -> None:
        device.scroll_until_text("手动补记", 5)
        device.tap_text("手动补记")
        device.wait_text("补记时间", 8)
        device.tap_text("运动")
        device.tap_text("+45分钟")
        device.scroll_until_text("保存记录", 6)
        device.tap_text("保存记录")
        device.scroll_to_top()
        device.wait_text("2 条记录", 10)

    def verify_activity_detail() -> None:
        device.tap_text("阅读", index=0)
        device.wait_text("秒表", 8)
        device.tap_text("查看活动")
        device.wait_text("概览", 8)
        device.wait_text("最近 7 天", 8)
        device.wait_text("一致性", 8)
        device.tap_text("日志")
        device.wait_text("全部记录", 8)
        device.wait_text("开心", 8, contains=True)
        device.press_back()
        device.wait_text("今日已记录", 8)

    def discard_short_timer() -> None:
        device.tap_text("阅读", index=0)
        device.wait_text("秒表", 8)
        device.tap_text("秒表")
        device.wait_text("开始计时", 8)
        device.tap_text("开始计时")
        device.allow_notification_prompt()
        device.wait_desc("暂停", 8)
        time.sleep(1.8)
        device.tap_desc("放弃")
        device.wait_text("放弃计时器？", 8)
        device.tap_text("放弃")
        device.wait_no_service(10)
        device.wait_text("2 条记录", 10)

    def check_timer_modes() -> None:
        device.tap_text("阅读", index=0)
        device.wait_text("秒表", 8)
        device.tap_text("倒计时")
        device.wait_text("开始计时", 8)
        device.wait_text("倒计时长度", 8)
        device.press_back()
        device.wait_text("今日已记录", 8)
        device.tap_text("阅读", index=0)
        device.wait_text("秒表", 8)
        device.tap_text("番茄钟")
        device.wait_text("开始计时", 8)
        device.wait_text("专注时长", 8, contains=True)
        device.press_back()
        device.wait_text("今日已记录", 8)

    def finish_from_bottom_bar() -> None:
        device.tap_text("阅读", index=0)
        device.wait_text("秒表", 8)
        device.tap_text("秒表")
        device.wait_text("开始计时", 8)
        device.tap_text("开始计时")
        device.allow_notification_prompt()
        device.wait_desc("暂停", 8)
        time.sleep(1.2)
        device.tap_desc("完成")
        device.wait_no_service(10)
        device.wait_text("3 条记录", 10)

    def inspect_activity_icons() -> None:
        device.tap_bottom_tab("活动")
        device.wait_text("把在意的事，变成看得见的时间", 8)
        device.tap_text("阅读", scroll=4)
        device.wait_text("秒表", 8)
        device.tap_desc("编辑活动")
        device.wait_text("编辑活动", 8)
        device.tap_text("点击更换图标")
        device.wait_text("选择图标", 8)
        device.tap_text("搜索图标")
        device.type_text("coffee")
        # Icon tiles expose their Chinese label as content-desc, not text.
        device.wait_desc("咖啡", 8)
        device.tap_desc("咖啡")
        device.wait_text("点击更换图标", 8)
        device.press_back()
        device.wait_text("把在意的事，变成看得见的时间", 8)

    def inspect_insights() -> None:
        device.tap_bottom_tab("洞察")
        device.wait_text("看见时间真正流向了哪里", 8)
        device.wait_text("总时长", 8)
        device.scroll_until_text("活动分布", 4)
        device.scroll_until_text("运动", 3)

    def inspect_year_insights() -> None:
        device.scroll_to_top()
        device.tap_text("年")
        device.wait_text("年度总览", 8)
        device.tap_desc("切换到活动时间分布")
        device.wait_text("活动时间分布", 8)
        chart = device.wait_desc("活动时间分布图，点按扇区切换活动", 8)
        x0, y0, x1, y1 = chart.bounds
        center_y = (y0 + y1) // 2
        left_x = int(x0 + (x1 - x0) * 0.25)
        right_x = int(x1 - (x1 - x0) * 0.25)
        device.shell("input", "swipe", str(right_x), str(center_y), str(left_x), str(center_y), "300")
        device.wait_text("每月合计", 8)
        device.shell("input", "swipe", str(left_x), str(center_y), str(right_x), str(center_y), "300")
        device.wait_text("活动时间分布", 8)
        # Dropdown chart selector
        device.tap_text("活动时间分布")
        device.wait_text("圆环", 8)
        device.tap_text("圆环")
        device.wait_text("圆环", 8)
        for title in ("每月合计", "圆环", "时段", "活动时间分布"):
            device.tap_desc("切换到" + title)
            device.wait_text(title, 8)
        device.tap_desc("切换到每月合计")
        device.wait_text("每月合计", 8)
        device.tap_desc("选择11月")
        device.wait_text("%d年11月" % datetime.now().year, 8, contains=True)

    def inspect_calendar() -> None:
        device.tap_bottom_tab("日历")
        device.wait_text("每一天，都有迹可循", 8)
        device.wait_text("补记", 8)
        device.wait_text("今天", 8)

    def inspect_settings() -> None:
        device.tap_desc("设置")
        device.wait_text("把 LifeLog 调整成更适合你的样子。", 8)
        device.wait_text("主题", 6)
        device.wait_text("导出备份", 6)
        device.press_back()
        device.wait_text("每一天，都有迹可循", 8)

    def reorder_home_activities() -> None:
        device.tap_bottom_tab("今天")
        device.wait_text("今日已记录", 8)
        device.tap_text("管理")
        device.wait_text("活动管理", 8)
        device.wait_text("拖拽右侧手柄排序", 8)
        reading = device.wait_desc("拖动排序：阅读", 8)
        sports = device.wait_desc("拖动排序：运动", 8)
        if reading.center[1] >= sports.center[1]:
            raise TestFailure("reading should start above sports")
        device.shell(
            "input", "swipe",
            str(reading.center[0]), str(reading.center[1]),
            str(sports.center[0]), str(sports.center[1]),
            "900",
        )
        time.sleep(1.0)
        reading_after = device.wait_desc("拖动排序：阅读", 8)
        sports_after = device.wait_desc("拖动排序：运动", 8)
        if reading_after.center[1] <= sports_after.center[1]:
            raise TestFailure("drag did not move reading below sports")

        device.press_back()
        device.wait_text("今日已记录", 8)
        nodes = device.dump_nodes()
        heading = next((n for n in nodes if n.text == "开始一项活动"), None)
        goals = next((n for n in nodes if n.text == "今日目标" and heading and n.bounds[1] > heading.bounds[1]), None)
        if heading is None or goals is None:
            raise TestFailure("home sections not found for order check")
        quick = {n.text: n for n in nodes if n.text in ("阅读", "运动") and heading.bounds[1] < n.bounds[1] < goals.bounds[1]}
        if "阅读" not in quick or "运动" not in quick:
            raise TestFailure("quick activities not found for order check")
        if quick["运动"].bounds[0] >= quick["阅读"].bounds[0]:
            raise TestFailure("home cards did not follow the dragged order")

    def finish() -> None:
        device.shell("am", "force-stop", PKG, check=False)
        device.shell("pm", "clear", PKG)
        device.shell("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)
        device.shell("input", "keyevent", "224", check=False)
        device.shell_text("wm dismiss-keyguard", check=False)
        device.shell("am", "start", "-W", "-n", "%s/%s" % (PKG, ACTIVITY))
        device.wait_text("今日已记录", 20)
        device.wait_text("0 条记录", 10)
        if device.service_active():
            raise TestFailure("cleanup left the timer service running")

    def flow() -> None:
        runner.step("Fresh install starts on Today with seeded activities", assert_fresh_home)
        runner.step("Open reading timer setup", open_timer)
        runner.step("Start stopwatch, foreground service and notification", start_stopwatch)
        runner.step("Record mood and enter full-screen focus mode", choose_mood_and_focus)
        runner.step("Pause and resume from the timer screen", pause_and_resume)
        runner.step("Leave timer running, finish from Today, save one log", leave_and_finish)
        runner.step("Add a 45-minute manual log for another activity", add_manual_log)
        runner.step("Open activity statistics and verify the saved mood", verify_activity_detail)
        runner.step("Abandon a short stopwatch session without logging", discard_short_timer)
        runner.step("Countdown and Pomodoro modes appear in the timer setup", check_timer_modes)
        runner.step("Finish a stopwatch from the new bottom bar", finish_from_bottom_bar)
        runner.step("Edit activity and search/select a coffee icon, then discard", inspect_activity_icons)
        runner.step("Open Insights and find the activity distribution", inspect_insights)
        runner.step("Switch year chart views and select a month", inspect_year_insights)
        runner.step("Open Calendar and find the selected day", inspect_calendar)
        runner.step("Open Settings and close it", inspect_settings)
        runner.step("Reorder home activities by dragging and verify", reorder_home_activities)
        runner.step("Clear test data and leave a clean Today screen", finish)

    return flow


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--apk", type=Path, default=root / "dist" / "LifeLog-1.0.0.apk")
    parser.add_argument("--serial", default=None)
    parser.add_argument("--report", type=Path, default=root / "docs" / "test-reports" / "xiaomi-device-e2e.json")
    parser.add_argument("--artifacts", type=Path, default=root / "docs" / "test-reports")
    parser.add_argument("--skip-install", action="store_true")
    args = parser.parse_args()

    if not args.apk.is_file():
        print("APK not found: %s" % args.apk, file=sys.stderr)
        return 2

    try:
        serial = resolve_serial(args.serial)
    except TestFailure as exc:
        print(str(exc), file=sys.stderr)
        return 2

    print("Device: %s" % serial)
    device = Device(serial, os.environ.get("ADB", "adb"))
    print("Device screen: %dx%d" % (device.width, device.height))

    old_stay_on = device.shell_text("settings get global stay_on_while_plugged_in", check=False).strip()
    old_stay_on = re.sub(r"[^0-9]", "", old_stay_on) or "0"
    device.shell_text("settings put global stay_on_while_plugged_in 7", check=False)
    device.shell("input", "keyevent", "224", check=False)
    device.shell_text("wm dismiss-keyguard", check=False)

    try:
        if not args.skip_install:
            device.install(args.apk)
        else:
            print("Skipping APK install (--skip-install)")
        device.shell("am", "force-stop", PKG, check=False)
        device.shell("pm", "clear", PKG)
        device.shell("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)
        device.shell("input", "keyevent", "224", check=False)
        device.shell_text("wm dismiss-keyguard", check=False)
        device.shell("am", "start", "-W", "-n", "%s/%s" % (PKG, ACTIVITY))
        device.wait_text("今日已记录", 20)
        time.sleep(1.5)

        runner = Runner(device, args.report, args.artifacts)
        report = {
            "apk": str(args.apk),
            "apkSha256": sha256(args.apk),
        }
        flow = build_flow(device, runner)
        failed = False
        try:
            runner.run(flow)
        except Exception as exc:
            failed = True
            print("\nFAILED: %s" % exc, file=sys.stderr)
            runner.save_failure_artifacts("e2e")
        finally:
            runner.write_report()
        # Attach APK metadata to the report after the run.
        data = json.loads(args.report.read_text(encoding="utf-8"))
        data.update(report)
        args.report.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

        print("\nReport: %s" % args.report)
        if failed:
            return 1
        print("All %d steps passed." % len(runner.steps))
        return 0
    except TestFailure as exc:
        print("Setup failed: %s" % exc, file=sys.stderr)
        return 2
    finally:
        device.shell_text("settings put global stay_on_while_plugged_in %s" % old_stay_on, check=False)


if __name__ == "__main__":
    sys.exit(main())
