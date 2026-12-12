package com.catjiang.xiaozhangben.capture

import com.catjiang.xiaozhangben.data.Category
import java.math.BigDecimal

data class Captured(val channel: String, val amount: Long, val merchant: String)

object Rules {
    const val PKG_WX = "com.tencent.mm"
    const val PKG_ALI = "com.eg.android.AlipayGphone"

    val channelLabel = mapOf("wechat" to "微信", "alipay" to "支付宝")

    private val amtRe = Regex("(?:[￥¥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*元)")
    private val spendRe = Regex("支付|付款|扣款|消费|转账|红包|打款|代扣|续费|购买|扫码付|自动扣|已扣|交易|支出")
    private val payTitleRe = Regex("微信支付|交易提醒|支付提醒|扣款提醒|消费提醒|付款成功|支付成功|支付宝积分?商城|账单提醒")
    private val excludeRe = Regex("退款|退回|已入账|已到账|存入|转入|收益|工资|报销|提现|溢缴款|信用卡还款|借呗|还款|收款成功|已收款|收款码|到账通知|收款通知|转账到账|收到转账|转入零钱")
    private val merchantRes = listOf(
        Regex("商户(?:名称)?[：:]\\s*([^\\n，。,；;￥¥]{2,30})"),
        Regex("收款方[：:]\\s*([^\\n，。,；;￥¥]{2,30})"),
        Regex("[在于]([^\\n，。,；;￥¥]{2,30}?)(?:扫码|付款|支付|消费)"),
        Regex("向([^\\n，。,；;￥¥]{1,20}?)(?:转账|付款|发红包|发送)"),
        Regex("付款给([^\\n，。,；;￥¥]{1,30})")
    )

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
        val full = title + "\n" + text
        if (!payTitleRe.containsMatchIn(title)) return null
        if (excludeRe.containsMatchIn(full)) return null
        if (!spendRe.containsMatchIn(full)) return null
        val amountMatch = pickAmount(full) ?: return null
        val yuan = (amountMatch.groupValues[1].ifBlank { amountMatch.groupValues[2] }).replace(",", "")
        val cents = try {
            BigDecimal(yuan).movePointRight(2).toLong()
        } catch (e: Exception) {
            return null
        }
        if (cents <= 0L || cents > 2_000_000_00L) return null
        val merchant = merchantRes.firstNotNullOfOrNull { it.find(full)?.groupValues?.get(1)?.trim() } ?: ""
        return Captured(channel, cents, merchant)
    }

    // 同一通知常有「原价/优惠/实付」多个金额。优先取明确实付语义后的金额，
    // 再退回唯一金额；不能机械取第一个，否则会把原价或优惠额记成支出。
    private fun pickAmount(full: String): MatchResult? {
        val matches = amtRe.findAll(full).toList()
        if (matches.isEmpty()) return null
        if (matches.size == 1) return matches.first()

        // 先明确识别实付语义；标签和金额之间允许隔着空格/冒号等少量字符。
        val strongLabels = listOf("实付", "实际支付", "已支付", "付款金额", "支付金额", "交易金额", "扣款金额", "消费金额")
        for (label in strongLabels) {
            val labelEnd = full.indexOf(label).takeIf { it >= 0 }?.plus(label.length) ?: continue
            matches.firstOrNull { it.range.first >= labelEnd && it.range.first - labelEnd <= 12 }?.let { return it }
        }
        val weakLabels = listOf("合计", "总计", "金额")
        for (label in weakLabels) {
            val labelEnd = full.indexOf(label).takeIf { it >= 0 }?.plus(label.length) ?: continue
            matches.firstOrNull { it.range.first >= labelEnd && it.range.first - labelEnd <= 12 }?.let { return it }
        }

        // 没有金额标签时按上下文打分：支付动作后的金额优先；
        // 原价/优惠/立减/红包前面的金额降权；其余金额保持中性。
        val actionRes = Regex("支付|付款|消费|扣款|转账")
        fun score(m: MatchResult): Int {
            val before = full.substring(maxOf(0, m.range.first - 16), m.range.first)
            val afterPos = m.range.last + 1
            var score = 0
            if (actionRes.findAll(before).any()) score += 3
            if (Regex("原价|原金额|市场价|优惠|立减|减免|红包").containsMatchIn(before)) score -= 5
            if (Regex("实付|支付|付款|消费|扣款").containsMatchIn(before.takeLast(8))) score += 2
            if (afterPos < full.length && Regex("^\\s*(元|￥|¥)?").containsMatchIn(full.substring(afterPos, minOf(full.length, afterPos + 8)))) score += 0
            return score
        }
        val scored = matches.mapIndexed { i, m -> Triple(m, score(m), i) }
        return scored.maxWithOrNull(compareBy<Triple<MatchResult, Int, Int>> { it.second }.thenBy { it.third })?.first
    }

    fun suggest(cats: List<Category>, text: String): String {
        for ((name, re) in catRules) {
            if (re.containsMatchIn(text)) {
                cats.firstOrNull { it.name == name }?.let { return it.id }
            }
        }
        return cats.firstOrNull { it.locked }?.id ?: "e8"
    }

    fun parseYuanToCents(input: String): Long? {
        val s = input.trim().replace(",", "").replace("￥", "").replace("¥", "")
        if (!Regex("^[0-9]{1,8}(\\.[0-9]{1,2})?$").matches(s)) return null
        return try {
            BigDecimal(s).movePointRight(2).toLong().takeIf { it > 0L }
        } catch (e: Exception) {
            null
        }
    }

    fun titleOk(title: String): Boolean = payTitleRe.containsMatchIn(title)

    fun diagnose(title: String, text: String): String {
        val full = title + "\n" + text
        return when {
            !payTitleRe.containsMatchIn(title) -> "标题非支付类"
            excludeRe.containsMatchIn(full) -> "命中排除词"
            amtRe.find(full) == null -> "无金额"
            !spendRe.containsMatchIn(full) -> "无支出关键词"
            else -> "应命中"
        }
    }
}
