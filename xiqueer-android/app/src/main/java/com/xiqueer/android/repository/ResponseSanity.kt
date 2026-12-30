package com.xiqueer.android.repository

import com.xiqueer.protocol.Timetable

/**
 * 响应"像不像真的"—— 专门为**服务端故障时不要毁掉本地数据**而存在。
 *
 * 起因(2026-11):学校教务那层的会话失效后,`getKb` 回了两样东西,
 * 而这两样各自要一种处理:
 *
 * 1. **一段学校教务的 HTML**(`凭证已失效,请重新登录!`)。它一解析就抛,
 *    缓存侥幸没被写坏 —— 但用户看到的是 `JsonSyntaxException` 这种谜语。
 * 2. **空 JSON `{}`**。这个才是真正伤人的:`parseTimetable({})` **不抛异常**,
 *    返回一张 `currentWeek=0 / maxWeek=0 / 七天全空` 的"课表",于是它**看起来像
 *    一次成功的刷新**,把本地那份好课表直接覆盖成了空 —— 用户再打开就什么都没有了。
 *
 * 所以判断标准不能是"能不能解析",而必须是"**这像不像一张课表**"。
 */
internal fun Timetable.looksLikeTimetable(): Boolean =
    currentWeek > 0 || maxWeek > 0 || !weekStart.isNullOrBlank() || days.any { it.isNotEmpty() }

/** 响应体是不是一个 JSON 对象/数组。服务端回网页时**不是**。 */
internal fun looksLikeJson(text: String): Boolean {
    val t = text.trim()
    return t.startsWith("{") || t.startsWith("[")
}

/**
 * 从服务端回的非 JSON 内容里抠出一句人话。
 *
 * 实测学校教务失效时回的是:
 * `<script>alert('温馨提示：凭证已失效，请重新登录!');...window.top.location.href='/lnzyjw/'`
 *
 * 抠不到就返回 null —— 不猜。
 */
internal fun serverHintOf(text: String): String? {
    // alert('…') / alert("…")
    val m = Regex("""alert\(\s*['"]([^'"]{2,120})['"]\s*\)""").find(text)
    if (m != null) return m.groupValues[1].trim().removePrefix("温馨提示：").removePrefix("温馨提示:").trim()
    // 退路:纯文本很短时直接给它(有些版本回的是裸文本)
    val flat = text.trim()
    if (flat.isNotEmpty() && flat.length <= 80 && '<' !in flat) return flat
    return null
}
