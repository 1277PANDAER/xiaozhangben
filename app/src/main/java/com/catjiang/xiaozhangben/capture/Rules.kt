package com.catjiang.xiaozhangben.capture

import com.catjiang.xiaozhangben.data.Category
import java.math.BigDecimal

data class Captured(val channel: String, val amount: Long, val merchant: String)

object Rules {
    const val PKG_WX = "com.tencent.mm"
    const val PKG_ALI = "com.eg.android.AlipayGphone"

    val channelLabel = mapOf("wechat" to "微信", "alipay" to "支付宝", "receipt" to "手动补录")

    private const val MAX_TEXT = 8192
    private const val MAX_CENTS = 200_000_000L
    private const val PAYMENT = "(?:支付|付款|消费|扣款|代扣|续费|支出|转账|交易)"
    private val payTitleRe = Regex(
        """^(?:\[\d+条(?:消息)?]\s*)?(?:【|\[)?(?:微信支付|微信记账助手|支付宝(?:消息)?|账单(?:提醒|通知)|""" +
            """(?:自动|免密|快捷|扫码)?$PAYMENT(?:成功|提醒|通知|凭证|详情))(?:】|])?(?:$|[\s:·【\[¥\d(]|已|扣款|支付|消费|交易|付款|服务|成功|提醒|通知|凭证)"""
    )
    private val servicePrefix = Regex("""^(?:【|\[)?(?:微信支付|支付宝)(?:】|]|:|\s)""")
    private val excludeRe = Regex(
        "退款|退回|退还|退货|冲正|撤销|取消|失败|未成功|交易关闭|已关闭|异常交易|交易异常|被拒|未完成|不成功|未扣|支付中(?!心)|扣款中|正在处理|支付请求|邀请(?:您|你)付款|" +
            "(?:待|请|需|未|将|拟|预|即将|正在)(?:您|你|自动|确认|完成|继续|进行){0,4}$PAYMENT|将于|将从|即将|请于|应支付|应付款|预授权|预扣|验证码|" +
            "入账|到账|存入|转入|收益|工资|报销|提现|溢缴款|借呗|还款|收入|收款(?!方|人|商户|单位|账户)|" +
            "收到|(?:向|给)(?:您|你)(?:的)?(?:付款|支付|转账|打款|发红包)|转给(?:您|你)|转账给(?:您|你)|" +
            "待领取|有机会|最高可|支付有礼|支付享|支付可|消费满|支付满|待使用|可享|即享|可得|立享|领券|" +
            "(?:累计|本月|本周|本日|今日)(?:支出|消费)|共(?:[0-9]{2,}|[2-9])笔"
    )
    private val merchantRes = listOf(
        Regex("""(?:交易商户|商户(?:名称|名)?|商家(?:名称)?|收款方|收款商户|收款单位|交易对方|对方户名|店铺名称)\s*(?::|\n)\s*([^\n,。;¥|]{1,48})"""),
        Regex("""(?:向|(?<!现)在|于(?![0-9]))\s*([^\n,。;¥:]{1,36}?)(?:扫码|快捷|POS|刷卡|免密|自动)?(?:付款|支付|消费|转账|扣款|发红包)"""),
        Regex("""(?:付款|支付|转账)给\s*([^\n,。;¥:]{1,36})""")
    )
    private val merchantTail = Regex("""(?:(?:支付方式|订单号|交易时间|交易金额|付款时间|支付时间):|\s+(?:实付|金额|交易|订单|余额|支付|付款|扣款|消费|商品|商户单号|商户号|时间|点击|查看)|\s*\d+(?:\.\d+)?元).*""")

    private fun merchant(full: String): String = merchantRes.firstNotNullOfOrNull { pattern ->
        pattern.find(full)?.groupValues?.get(1)?.replace(merchantTail, "")?.trim()?.takeIf {
            it.isNotBlank() && it !in listOf("你", "您", "本人", "对方") && !it.all(Char::isDigit)
        }
    }.orEmpty()

    private val catRules = listOf(
        "交通" to Regex("地铁|公交|乘车码|出行|滴滴|打车|加油|中国石化|中国石油|停车|充电桩|12306|铁路|火车票|机票|航班|单车|骑行|高速费|ETC"),
        "吃饭" to Regex("餐|饭|吃|外卖|饿了么|美团|food|咖啡|奶茶|茶饮|面馆|烧烤|火锅|小吃|零食|水果|便利|超市|餐厅|饭店"),
        "衣服" to Regex("服饰|女装|男装|童装|鞋|优衣库|ZARA|以纯|太平鸟|耐克|阿迪|安踏|李宁"),
        "娱乐" to Regex("电影|影院|游戏|点卡|视频会员|音乐会员|演出|演唱会|门票|KTV|网咖|桌游|密室|剧本杀"),
        "学习" to Regex("书店|文具|网课|课程|教育|考试|报名费|学费|培训"),
        "医疗" to Regex("医院|药店|药房|诊所|门诊|挂号|体检|口腔"),
        "日常" to Regex("水电|燃气|物业|话费|流量|宽带|日用|理发|家政|维修|快递|驿站")
    )

    fun parse(pkg: String, title: String, text: String): Captured? {
        val channel = when (pkg) {
            PKG_WX -> "wechat"
            PKG_ALI -> "alipay"
            else -> return null
        }
        return analyze(channel, title, text).captured
    }

    // 通知标题是应用/发件人筛选条件，不能把“微信支付”四个字本身当付款动作。
    fun titleOk(title: String): Boolean = payTitleRe.containsMatchIn(normalize(title))

    private fun allowedTitle(title: String, body: String): Boolean =
        payTitleRe.containsMatchIn(title) || ((title.isEmpty() || title == "微信") && servicePrefix.containsMatchIn(body))

    fun diagnose(title: String, text: String): String = analyze("", title, text).reason

    private data class Analysis(val reason: String, val captured: Captured? = null)

    private fun analyze(channel: String, title: String, text: String): Analysis {
        if (text.length > MAX_TEXT || title.length > MAX_TEXT) return Analysis("文本过长")
        val body = normalize(text)
        val heading = normalize(title)
        if (!allowedTitle(heading, body)) return Analysis("标题非支付类")
        val full = "$heading\n$body"
        if (excludeRe.containsMatchIn(full)) return Analysis("命中排除词")

        // 先区分支出金额与余额、优惠等，再校验金额。不能在实付为零或格式有误时改取其他数字。
        var outgoing = outgoingRe.containsMatchIn(full)
        val hasActualPaid = actualPaidRe.containsMatchIn(full)
        var candidate: Long? = null
        var sawAmount = false
        for (match in numberRe.findAll(full)) {
            val (unit, number, yuan) = match.destructured
            val prefix = full.substring(maxOf(0, match.range.first - 32), match.range.first)
            val before = prefix.trimEnd()
            val after = full.substring(match.range.last + 1, minOf(full.length, match.range.last + 17))
            if (unit.isEmpty() && yuan.isEmpty()) {
                val amountField = fieldRe.containsMatchIn(before) && fieldEndRe.containsMatchIn(after)
                val amountLine = outgoing && number.contains('.') && lineStartRe.containsMatchIn(prefix) && lineEndRe.containsMatchIn(after)
                if (!amountField && !amountLine) continue
            } else if ((unit.isEmpty() && before.endsWith('.')) || malformedTailRe.containsMatchIn(after)) {
                return Analysis("金额异常")
            }
            sawAmount = true
            if (ignoreBeforeRe.containsMatchIn(before) || ignoreAfterRe.containsMatchIn(after)) continue
            // 交易金额可能是优惠前价格，仅在实付字段同时存在时让位。
            if (hasActualPaid && grossAmountRe.containsMatchIn(before)) continue
            if (before.endsWith('+')) return Analysis("金额方向不明确")
            if (actionRe.containsMatchIn(before) || actionAfterRe.containsMatchIn(after)) outgoing = true
            val amount = cents(number)?.takeIf { it <= MAX_CENTS } ?: return Analysis("金额异常")
            // 折叠与展开通知可能重复同一个金额。
            if (candidate != null && candidate != amount) return Analysis("存在多笔或金额不明确")
            candidate = amount
        }
        if (candidate == null || !outgoing) return Analysis(if (sawAmount) "无支出关键词" else "无金额")
        return Analysis("应命中", Captured(channel, candidate, merchant(full)))
    }

    private val outgoingRe = Regex(
        "(?:支付|付款|扣款|代扣|消费|续费)成功|成功(?:支付|付款|扣款|代扣|消费|续费)|" +
            "已(?:支付|付款|扣款|代扣|消费|续费)|支出|(?:向|给)[^,。;\\n]{1,32}(?:转账|付款|支付|发红包)|(?:付款|支付|转账)给|(?:通过|使用|经)微信支付"
    )
    private val actionRe = Regex(
        """(?:实付|实际支付|实际付款|(?<!微信)支付|付款|代扣|扣款|扣费|续费|已扣|已扣除|消费|支出|转出|刷卡|扫码付)(?:金额|成功)?\s*[:=]?\s*[-−]?$"""
    )
    private val actionAfterRe = Regex("""^(?:的)?(?:支出|消费|扣款|付款|支付成功|已支付|已扣款)""")
    private val fieldRe = Regex("""(?:金额|实付|实际支付|实际付款|支出|已支付)\s*[:=]?\s*[-−]?$""")
    private val fieldEndRe = Regex("""^(?:$|[\s,。;|]|支付|付款|商户|订单|余额|交易|时间|优惠|使用|收款方)""")
    private val lineStartRe = Regex("""(?:^|\n)\s*[-−]?\s*$""")
    private val lineEndRe = Regex("""^[ \t\r]*(?:\n|$)""")
    private val actualPaidRe = Regex(
        """(?:实付|实际支付|实际付款|实际扣款|已支付|已付款|已扣款)(?:金额)?\s*[:=]?\s*[-−]?\s*(?:¥|人民币|RMB|CNY|[0-9])"""
    )
    private val grossAmountRe = Regex("""(?<!实际)(?<!已)(?:交易金额|消费金额|支付金额|付款金额|应付金额|合计|总计)\s*[:=]?$""")
    private val ignoreBeforeRe = Regex(
        """(?:原价|原金额|市场价|订单金额|订单总额|商品金额|商品总额|总价|余额|结余|额度|限额|积分|优惠|减免|立减|折扣|红包|抵扣|减|省|返现|手续费|补贴|满|返|可领|奖励|优惠券|代金券)(?:后剩余|为|还剩|剩余|金额|合计|共)?\s*[:=]?\s*[-+−]?$"""
    )
    private val ignoreAfterRe = Regex("""^(?:的)?(?:优惠券|代金券|红包|现金券|抵用券|起送|起享|补贴)""")

    // 整体读取数字片段，避免把 12.345 或 1,23.00 截成合法的小额支出。
    private val numberRe = Regex("""(?:(¥|人民币|RMB|CNY)\s*)?([0-9]+(?:[.,][0-9]+)*+)(?:\s*(元))?""", RegexOption.IGNORE_CASE)
    private val malformedTailRe = Regex("""^(?:[.,][.,0-9]|万|亿)""")
    private val validNumber = Regex("""(?:[0-9]{1,8}|[0-9]{1,3}(?:,[0-9]{3}){1,2})(?:\.[0-9]{1,2})?""")

    private fun cents(number: String): Long? {
        if (!validNumber.matches(number)) return null
        val clean = number.replace(",", "")
        if (clean.substringBefore('.').length > 8) return null
        return BigDecimal(clean).movePointRight(2).longValueExact().takeIf { it > 0L }
    }

    fun parseYuanToCents(input: String): Long? = cents(normalize(input).removePrefix("¥").trim())

    private fun normalize(raw: String): String = buildString(raw.length) {
        for (char in raw) when (char) {
            in '！'..'～' -> append(char - 0xFEE0)
            '￥' -> append('¥')
            '\u200B', '\uFEFF' -> Unit
            '\u00A0', '\u3000', '\u202F' -> append(' ')
            else -> append(char)
        }
    }.trim()

    fun suggest(cats: List<Category>, text: String): String {
        for ((name, re) in catRules) {
            if (re.containsMatchIn(text)) {
                cats.firstOrNull { it.name == name }?.let { return it.id }
            }
        }
        return cats.firstOrNull { it.locked }?.id ?: "e8"
    }
}
