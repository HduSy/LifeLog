package com.lifelog.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(
    val key: String,
    val label: String,
    val group: String,
    val icon: ImageVector,
    val keywords: String,
)

val IconGroups = listOf("全部", "工作", "学习", "健康与健身", "饮食", "生活", "娱乐", "其他")

val IconOptions: List<IconOption> = listOf(
    IconOption("work", "工作", "工作", Icons.Outlined.Work, "工作 上班 办公 公文包 briefcase office job"),
    IconOption("code", "编程", "工作", Icons.Outlined.Code, "编程 代码 开发 程序 code develop"),
    IconOption("laptop", "电脑", "工作", Icons.Outlined.Laptop, "电脑 笔记本 办公 laptop computer"),
    IconOption("business_center", "项目", "工作", Icons.Outlined.BusinessCenter, "项目 业务 公文包 project business"),
    IconOption("groups", "会议", "工作", Icons.Outlined.Groups, "会议 团队 协作 沟通 meeting team"),
    IconOption("campaign", "沟通", "工作", Icons.Outlined.Campaign, "沟通 演讲 宣布 营销 campaign"),
    IconOption("language", "语言", "学习", Icons.Outlined.Language, "语言 外语 英语 地球 language globe"),
    IconOption("school", "课程", "学习", Icons.Outlined.School, "学习 课程 学校 学位 school study"),
    IconOption("menu_book", "阅读", "学习", Icons.Outlined.MenuBook, "阅读 读书 书 学习 book read"),
    IconOption("edit", "写作", "学习", Icons.Outlined.Edit, "写作 编辑 笔记 铅笔 write note edit"),
    IconOption("psychology", "思考", "学习", Icons.Outlined.Psychology, "思考 心理 大脑 思维 think brain"),
    IconOption("calculate", "数学", "学习", Icons.Outlined.Calculate, "数学 计算 练习 算术 math calculate"),
    IconOption("science", "实验", "学习", Icons.Outlined.Science, "实验 科学 研究 化学 science lab"),
    IconOption("draw", "绘画", "学习", Icons.Outlined.Draw, "绘画 画 设计 素描 draw design"),
    IconOption("palette", "艺术", "学习", Icons.Outlined.Palette, "艺术 调色板 设计 色彩 art palette"),
    IconOption("brush", "练习", "学习", Icons.Outlined.Brush, "练习 书法 画笔 刷子 practice brush"),
    IconOption("directions_run", "跑步", "健康与健身", Icons.Outlined.DirectionsRun, "跑步 运动 有氧 健身 run cardio"),
    IconOption("self_improvement", "冥想", "健康与健身", Icons.Outlined.SelfImprovement, "冥想 正念 瑜伽 呼吸 meditate yoga"),
    IconOption("fitness_center", "力量", "健康与健身", Icons.Outlined.FitnessCenter, "力量 健身 举重 哑铃 gym lift"),
    IconOption("sports_basketball", "球类", "健康与健身", Icons.Outlined.SportsBasketball, "篮球 球类 运动 比赛 basketball sport"),
    IconOption("directions_walk", "散步", "健康与健身", Icons.Outlined.DirectionsWalk, "散步 走路 步行 户外 walk"),
    IconOption("spa", "放松", "健康与健身", Icons.Outlined.Spa, "放松 护理 瑜伽 水疗 relax spa"),
    IconOption("favorite", "健康", "健康与健身", Icons.Outlined.Favorite, "健康 心脏 心率 爱 heart health"),
    IconOption("bedtime", "睡眠", "健康与健身", Icons.Outlined.Bedtime, "睡眠 休息 月亮 早睡 sleep bedtime"),
    IconOption("health_and_safety", "体检", "健康与健身", Icons.Outlined.HealthAndSafety, "健康 安全 体检 医疗 health"),
    IconOption("sports_soccer", "足球", "健康与健身", Icons.Outlined.SportsSoccer, "足球 运动 比赛 球 soccer"),
    IconOption("restaurant", "用餐", "饮食", Icons.Outlined.Restaurant, "吃饭 用餐 饮食 餐厅 meal eat"),
    IconOption("local_cafe", "咖啡", "饮食", Icons.Outlined.LocalCafe, "咖啡 茶 饮品 咖啡馆 coffee tea"),
    IconOption("fastfood", "快餐", "饮食", Icons.Outlined.Fastfood, "快餐 汉堡 外卖 简餐 fastfood"),
    IconOption("local_bar", "饮品", "饮食", Icons.Outlined.LocalBar, "饮品 酒吧 酒 饮料 drink bar"),
    IconOption("ramen_dining", "面食", "饮食", Icons.Outlined.RamenDining, "面条 拉面 面食 汤面 ramen noodle"),
    IconOption("bakery_dining", "烘焙", "饮食", Icons.Outlined.BakeryDining, "烘焙 面包 甜点 早餐 bakery bread"),
    IconOption("local_pizza", "披萨", "饮食", Icons.Outlined.LocalPizza, "披萨 意大利 食物 pizza food"),
    IconOption("icecream", "甜点", "饮食", Icons.Outlined.Icecream, "甜点 冰淇淋 雪糕 零食 icecream"),
    IconOption("home", "居家", "生活", Icons.Outlined.Home, "居家 家 房子 整理 home house"),
    IconOption("cleaning_services", "家务", "生活", Icons.Outlined.CleaningServices, "家务 打扫 清洁 整理 clean chore"),
    IconOption("shopping_bag", "购物", "生活", Icons.Outlined.ShoppingBag, "购物 买东西 采购 袋子 shopping"),
    IconOption("savings", "理财", "生活", Icons.Outlined.Savings, "理财 储蓄 存钱 预算 save money"),
    IconOption("pets", "宠物", "生活", Icons.Outlined.Pets, "宠物 猫 狗 陪伴 pet"),
    IconOption("local_florist", "园艺", "生活", Icons.Outlined.LocalFlorist, "园艺 植物 花 花园 garden flower"),
    IconOption("build", "维修", "生活", Icons.Outlined.Build, "维修 手工 制作 修东西 build fix diy"),
    IconOption("volunteer_activism", "公益", "生活", Icons.Outlined.VolunteerActivism, "公益 志愿 帮助 捐赠 volunteer help"),
    IconOption("movie", "电影", "娱乐", Icons.Outlined.Movie, "电影 影视 看剧 视频 movie film"),
    IconOption("music_note", "音乐", "娱乐", Icons.Outlined.MusicNote, "音乐 听歌 乐器 唱歌 music"),
    IconOption("sports_esports", "游戏", "娱乐", Icons.Outlined.SportsEsports, "游戏 手游 娱乐 电竞 game"),
    IconOption("photo_camera", "摄影", "娱乐", Icons.Outlined.PhotoCamera, "摄影 拍照 相机 记录 camera"),
    IconOption("flight", "旅行", "娱乐", Icons.Outlined.Flight, "旅行 飞行 度假 出游 travel flight"),
    IconOption("celebration", "聚会", "娱乐", Icons.Outlined.Celebration, "聚会 庆祝 派对 节日 party"),
    IconOption("tv", "追剧", "娱乐", Icons.Outlined.Tv, "追剧 电视 视频 节目 tv"),
    IconOption("headphones", "播客", "娱乐", Icons.Outlined.Headphones, "播客 听音频 耳机 有声书 podcast"),
    IconOption("chat_bubble_outline", "聊天", "其他", Icons.Outlined.ChatBubbleOutline, "聊天 消息 社交 对话 chat"),
    IconOption("phone_iphone", "手机", "其他", Icons.Outlined.PhoneIphone, "手机 刷手机 屏幕 数码 phone"),
    IconOption("lightbulb", "灵感", "其他", Icons.Outlined.Lightbulb, "灵感 创意 想法 计划 idea"),
    IconOption("label", "标签", "其他", Icons.Outlined.Label, "标签 分类 其他 标记 label"),
    IconOption("star", "收藏", "其他", Icons.Outlined.Star, "收藏 星级 重要 喜欢 star"),
    IconOption("more_horiz", "更多", "其他", Icons.Outlined.MoreHoriz, "更多 其他 杂项 more"),
)

private val iconsByKey = IconOptions.associateBy { it.key }

fun iconFor(key: String): ImageVector = iconsByKey[key]?.icon ?: Icons.Outlined.Circle

fun iconLabel(key: String): String = iconsByKey[key]?.label ?: "活动"

fun searchIcons(query: String, group: String): List<IconOption> {
    val q = query.trim().lowercase()
    return IconOptions.filter { option ->
        (group == "全部" || option.group == group) &&
            (q.isEmpty() || option.label.lowercase().contains(q) || option.keywords.lowercase().contains(q) || option.key.lowercase().contains(q))
    }
}
