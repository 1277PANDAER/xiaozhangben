package com.catjiang.xiaozhangben.capture

import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Defaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 抓取解析规则回归测试（纯 JVM，不需要真机/模拟器：./gradlew.bat testDebugUnitTest）
 *
 * 用例来源：
 *  - 「真机」= docs/auto-capture-design.md 里记录过的真实通知文案
 *  - 「自测」= CaptureService.selfTest 发出的文案
 *  - 「示例」= 按微信/支付宝常见文案构造（真机日志未留存的字段会在注释里标明）
 * 改 capture/Rules.kt 后先跑这个，再上真机小额支付。
 */
class RulesTest {

    private val wx = Rules.PKG_WX
    private val ali = Rules.PKG_ALI
    private val cats: List<Category> = Defaults.categories

    private fun parse(pkg: String, title: String, text: String): Captured? =
        Rules.parse(pkg, title, text)

    // ---------- 应命中 ----------

    @Test
    fun `微信典型付款通知_命中并取出商户`() {
        val c = parse(wx, "微信支付", "你已支付￥18.80\n商户名称：罗森便利店")
        assertEquals(1880L, c!!.amount)
        assertEquals("wechat", c.channel)
        assertEquals("罗森便利店", c.merchant)
    }

    @Test
    fun `支付宝元字文案_真机13_40元_金额不带货币符号也要命中`() {
        // 正文来自真机日志（v1.2.3 修复的漏抓案例）；标题未在日志中留存，此处用支付成功代表
        val c = parse(ali, "支付成功", "你有一笔13.40元的支出，点击领取6个支付宝积分。")
        assertEquals(1340L, c!!.amount)
        assertEquals("alipay", c.channel)
        assertEquals("", c.merchant)
    }

    @Test
    fun `自测文案_连通性测试`() {
        val c = parse(wx, "微信支付【自测】", "你已支付￥0.01 商户：连通性测试")
        assertEquals(1L, c!!.amount)
        assertEquals("连通性测试", c.merchant)
    }

    @Test
    fun `千分位金额`() {
        assertEquals(123456L, parse(wx, "微信支付", "你已支付￥1,234.56")!!.amount)
    }

    @Test
    fun `转账给某人_商户取被转方`() {
        val c = parse(wx, "微信支付", "你已向张三转账￥50.00")
        assertEquals(5000L, c!!.amount)
        assertEquals("张三", c.merchant)
    }

    @Test
    fun `元后缀一位小数_消费关键词`() {
        assertEquals(850L, parse(wx, "微信支付", "消费 8.5元")!!.amount)
    }

    @Test
    fun `多金额_优先取实付而不是原价或优惠`() {
        val c = parse(wx, "微信支付", "商品原价￥100.00，优惠￥10.00，实付￥90.00\n商户名称：测试商户")
        assertEquals(9000L, c!!.amount)
    }

    @Test
    fun `多金额_已支付标签优先`() {
        val c = parse(ali, "支付成功", "订单金额￥88.00 已支付￥80.00 优惠￥8.00")
        assertEquals(8000L, c!!.amount)
    }

    @Test
    fun `多金额_无实付标签时跳过原价`() {
        val c = parse(wx, "微信支付", "原价￥100.00 支付￥90.00")
        assertEquals(9000L, c!!.amount)
    }

    @Test
    fun `收款码和到账通知_即使带支付词也必须拒绝`() {
        assertNull(parse(wx, "微信支付", "收款码到账通知 ￥100.00"))
        assertNull(parse(ali, "账单提醒", "你收到转账￥200.00"))
    }

    // ---------- 应拒绝（宁缺勿噪） ----------

    @Test
    fun `红包广告_标题非支付类_必须拒绝_v1_3_2修复`() {
        // 真机日志原文：命中 支付宝 -￥12 | 支付宝卡包 —— 营销文案曾穿透过旧规则
        assertNull(parse(ali, "支付宝卡包", "你有1个红包待领取，支付立减￥12"))
    }

    @Test
    fun `退款到账_排除`() {
        assertNull(parse(wx, "微信支付", "退款到账 ￥18.80"))
    }

    @Test
    fun `收款已入账_排除`() {
        assertNull(parse(ali, "支付成功", "你收到一笔转账，已入账￥100.00"))
    }

    @Test
    fun `信用卡还款_排除`() {
        assertNull(parse(ali, "支付提醒", "信用卡还款￥500.00 成功"))
    }

    @Test
    fun `提现已到账_排除`() {
        assertNull(parse(ali, "账单提醒", "提现￥200.00 已到账"))
    }

    @Test
    fun `收益到账_排除`() {
        assertNull(parse(ali, "账单提醒", "收益到账￥3.20"))
    }

    @Test
    fun `标题是支付类但无金额_拒绝`() {
        assertNull(parse(wx, "微信支付", "你有一笔支出"))
    }

    @Test
    fun `非微信支付宝包名_一律不处理`() {
        assertNull(parse("com.other.app", "微信支付", "你已支付￥18.80"))
        assertNull(parse("com.android.shell", "支付成功", "你已支付￥18.80"))
    }

    @Test
    fun `金额为零或超出上限_拒绝`() {
        assertNull(parse(wx, "微信支付", "你已支付￥0.00"))
        assertNull(parse(wx, "微信支付", "你已支付￥2000000.01"))
        assertEquals(200000000L, parse(wx, "微信支付", "你已支付￥2000000.00")!!.amount)
    }

    // ---------- 建议分类 ----------

    @Test
    fun `建议分类映射`() {
        assertEquals("e6", Rules.suggest(cats, "地铁乘车码扣款"))     // 交通
        assertEquals("e1", Rules.suggest(cats, "罗森便利店"))         // 吃饭（便利/超市关键词）
        assertEquals("e1", Rules.suggest(cats, "喜茶 奶茶"))          // 吃饭
        assertEquals("e5", Rules.suggest(cats, "优衣库"))             // 衣服
        assertEquals("e4", Rules.suggest(cats, "万达影城 电影票"))    // 娱乐
        assertEquals("e2", Rules.suggest(cats, "当当书店"))           // 学习
        assertEquals("e7", Rules.suggest(cats, "同仁堂药店"))         // 医疗
        assertEquals("e3", Rules.suggest(cats, "小区物业费"))         // 日常
    }

    @Test
    fun `建议分类映射不到时归其他`() {
        assertEquals("e8", Rules.suggest(cats, "某不明商户 XYZ"))
        assertTrue(cats.first { it.id == "e8" }.locked)
    }

    @Test
    fun `分类被删后归其他_兜底不崩`() {
        val onlyOther = cats.filter { it.locked }
        assertEquals("e8", Rules.suggest(onlyOther, "地铁乘车码"))
    }

    // ---------- 诊断信息（设置页日志用） ----------

    @Test
    fun `diagnose_给出忽略原因`() {
        assertEquals("标题非支付类", Rules.diagnose("支付宝卡包", "你有1个红包待领取￥12"))
        assertEquals("命中排除词", Rules.diagnose("微信支付", "退款到账 ￥18.80"))
        assertEquals("无金额", Rules.diagnose("微信支付", "你有一笔支出"))
        // 注意：diagnose 会把标题拼进正文一起判，所以"无支出关键词"只能用一个不含支出词的支付类标题来触发
        assertEquals("无支出关键词", Rules.diagnose("账单提醒", "￥18.80"))
        assertEquals("应命中", Rules.diagnose("微信支付", "你已支付￥18.80"))
        assertTrue(Rules.titleOk("微信支付"))
        assertFalse(Rules.titleOk("支付宝卡包"))
    }

    // ---------- 待确认页手输金额解析 ----------

    @Test
    fun `手输金额解析`() {
        assertEquals(1250L, Rules.parseYuanToCents("12.5"))
        assertEquals(1250L, Rules.parseYuanToCents("12.50"))
        assertEquals(123400L, Rules.parseYuanToCents("￥1,234"))
        assertEquals(1L, Rules.parseYuanToCents("0.01"))
        assertNull(Rules.parseYuanToCents("0"))
        assertNull(Rules.parseYuanToCents("-5"))
        assertNull(Rules.parseYuanToCents("abc"))
        assertNull(Rules.parseYuanToCents("12.345"))
        assertNull(Rules.parseYuanToCents("123456789"))
    }
}
