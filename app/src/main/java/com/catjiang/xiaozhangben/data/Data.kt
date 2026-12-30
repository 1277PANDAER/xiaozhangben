package com.catjiang.xiaozhangben.data

import android.app.Application
import android.content.Context
import com.catjiang.xiaozhangben.capture.BillCsvResult
import com.catjiang.xiaozhangben.capture.ReviewItem
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.capture.prepareReview
import com.catjiang.xiaozhangben.capture.suspectIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Index
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.Update
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

fun emo(vararg codes: Int): String {
    val sb = StringBuilder()
    for (c in codes) sb.appendCodePoint(c)
    return sb.toString()
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val locked: Boolean = false,
    val sort: Int = 0,
    // 云同步用：updatedAt 参与冲突判定（大者胜），deletedAt 做墓碑（软删除）
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    // kind：0=支出分类（历史数据默认），1=收入分类
    @ColumnInfo(defaultValue = "0") val kind: Int = 0
)

@Entity(tableName = "transactions", indices = [Index(value = ["uid"], unique = true)])
data class Tx(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val catId: String,
    val amount: Long,
    val note: String = "",
    val at: Long,
    val created: Long,
    val updated: Long? = null,
    @ColumnInfo(defaultValue = "0") val src: Int = 0,
    // uid：跨设备的稳定身份（本机 id 仍是自增主键，不动 UI/DAO 调用）
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    // deletedAt：软删除时间戳。非空=已删除，界面过滤掉，同步时作为墓碑上传
    val deletedAt: Long? = null,
    // type：0=支出（历史数据默认），1=收入
    @ColumnInfo(defaultValue = "0") val type: Int = 0,
    // tripId：归入哪次「旅程归纳」（null = 不归入任何旅程）
    val tripId: Long? = null
)

/**
 * 【已停用的功能，勿删】旅程归纳的实体。
 *
 * v1.10.0 加过、v1.10.1 按用户要求撤掉了界面与逻辑。
 * 但 **实体和 MIGRATION_5_6 必须保留**：手机上的数据库已经升到 v6（有 trips 表和
 * transactions.tripId 列），删掉实体会改变 Room 的 schema identity hash，导致启动时
 * "Room cannot verify the data integrity" 直接崩溃。保留成本为零（空表 + 全 null 列）。
 */
@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startAt: Long,
    /** null = 进行中；非空 = 已结束 */
    val endAt: Long? = null,
    val created: Long,
    @ColumnInfo(defaultValue = "0") val updated: Long = 0L,
    val deletedAt: Long? = null
)

/** 生成跨设备唯一 id。不用 java.util.UUID 是为了避免额外 import 冲突。 */
fun newUid(): String = java.util.UUID.randomUUID().toString().replace("-", "")

@Entity(tableName = "pendings")
data class Pending(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channel: String,
    val amount: Long,
    val merchant: String = "",
    val catId: String,
    val at: Long,
    val created: Long
)

@Entity(tableName = "signals")
data class Signal(
    @PrimaryKey val key: String,
    val seen: Long
)

@Dao
interface AppDao {
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY at DESC")
    fun txFlow(): Flow<List<Tx>>

    @Query("SELECT * FROM transactions")
    suspend fun allTx(): List<Tx>

    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY sort, id")
    fun catFlow(): Flow<List<Category>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun catCount(): Int

    @Query("SELECT COUNT(*) FROM categories WHERE kind = :kind AND deletedAt IS NULL")
    suspend fun catCountOfKind(kind: Int): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCats(list: List<Category>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTxIgnore(list: List<Tx>): List<Long>

    @Query("SELECT id FROM transactions")
    suspend fun txIds(): List<Long>

    @Query("SELECT uid FROM transactions")
    suspend fun txUids(): List<String>

    @Query("SELECT * FROM pendings WHERE id = :id")
    suspend fun pendingById(id: Long): Pending?

    @Insert
    suspend fun insertTx(t: Tx): Long

    // 仅修改表单字段，不能把编辑期间已删除的记录重新写活。
    @Query("UPDATE transactions SET catId=:category, amount=:amount, note=:note, `at`=:at, updated=:now WHERE id=:id AND deletedAt IS NULL AND type=0")
    suspend fun editExpense(id: Long, category: String, amount: Long, note: String, at: Long, now: Long): Int

    @Delete
    suspend fun deleteTx(t: Tx)

    // 软删除：保留行做同步墓碑，界面查询已过滤 deletedAt IS NULL
    @Query("UPDATE transactions SET deletedAt = :ts, updated = :ts WHERE id = :id AND deletedAt IS NULL")
    suspend fun softDeleteTx(id: Long, ts: Long): Int

    @Query("UPDATE categories SET deletedAt = :ts, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteCat(id: String, ts: Long)

    @Update
    suspend fun updateCat(c: Category)

    @Query("UPDATE transactions SET catId = :to WHERE catId = :from")
    suspend fun reassign(from: String, to: String)

    @Delete
    suspend fun deleteCat(c: Category)

    @Query("SELECT * FROM pendings ORDER BY at DESC")
    fun pendingFlow(): Flow<List<Pending>>

    @Insert
    suspend fun insertPending(p: Pending): Long

    @Delete
    suspend fun deletePending(p: Pending)

    @Query("SELECT COUNT(*) FROM signals WHERE key = :k")
    suspend fun hasSignal(k: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putSignalIgnore(s: Signal): Long

    /**
     * 原子接收一条通知：检查签名、插入待确认、写入签名必须同一事务。
     * 返回 true = 新入队；false = 同一事件已处理过。
     *
     * 不能拆成 hasSignal()/insertPending()/putSignal() 三次独立调用，
     * 否则 posted 与 sweep 并发时可能重复入队，或出现“签名写成功但待确认没插入”。
     */
    @Transaction
    suspend fun acceptCaptured(pending: Pending, signal: Signal): Boolean {
        // 先抢占事件签名；IGNORE 返回 -1 表示同一事件已被别的线程处理。
        if (putSignalIgnore(signal) == -1L) return false
        insertPending(pending)
        return true
    }

    /** 兼容旧通知签名。展开版多出单号时，补登记另一个标识，不重复生成候选。 */
    @Transaction
    suspend fun acceptNotice(pending: Pending, legacy: Signal, key: String): Boolean {
        val fresh = putSignalIgnore(legacy) != -1L
        val newOrder = key == legacy.key || putSignalIgnore(Signal(key, legacy.seen)) != -1L
        if (!fresh || !newOrder) return false
        insertPending(pending)
        return true
    }

    @Query("SELECT `key` FROM signals WHERE `key` LIKE 'bill:%'")
    suspend fun billSignals(): List<String>

    @Query("DELETE FROM signals WHERE seen < :before AND `key` NOT LIKE 'bill:%'")
    suspend fun pruneSignals(before: Long)
}

@Database(entities = [Category::class, Tx::class, Pending::class, Signal::class, Trip::class], version = 6, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        // v1.0.0 未导出 schema，@AutoMigration 无法在编译期生成迁移（实测生成列表为空），
        // 故手写迁移；SQL 必须与 Room 生成的建表/校验语句一致，否则启动校验崩溃。
        @Volatile
        private var inst: AppDb? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `pendings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `channel` TEXT NOT NULL, `amount` INTEGER NOT NULL, `merchant` TEXT NOT NULL, `catId` TEXT NOT NULL, `at` INTEGER NOT NULL, `created` INTEGER NOT NULL)")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `src` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `signals` (`key` TEXT NOT NULL, `seen` INTEGER NOT NULL, PRIMARY KEY(`key`))")
            }
        }

        // v4：为云同步打底。本机自增主键 id 保持不变（不动任何 UI/DAO 调用），
        // 另加 uid 做跨设备身份、deletedAt 做墓碑、categories.updatedAt 做冲突判定。
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // transactions: uid 先给空默认值，回填后再建唯一索引
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `uid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE `transactions` SET `uid` = lower(hex(randomblob(16))) WHERE `uid` = ''")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_uid` ON `transactions` (`uid`)")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `deletedAt` INTEGER")
                // categories
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `deletedAt` INTEGER")
                // 存量分类给出可比的更新时间基准
                db.execSQL("UPDATE `categories` SET `updatedAt` = 1 WHERE `updatedAt` = 0")
            }
        }

        // v5：加「收入」支持。type/kind 都追加在表尾，与实体字段顺序一致
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `type` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `kind` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // v6：旅程归纳。trips 新表 + transactions.tripId（可空，null=不归入任何旅程）
        // 【迁移必须保留】v1.10.1 撤掉了旅程功能，但用户设备上的库已经是 v6；
        // 删掉这条迁移会让 v5 老库无法升级到 v6，且 Room 版本号不能回退。
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `trips` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`startAt` INTEGER NOT NULL, " +
                        "`endAt` INTEGER, " +
                        "`created` INTEGER NOT NULL, " +
                        "`updated` INTEGER NOT NULL DEFAULT 0, " +
                        "`deletedAt` INTEGER)"
                )
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripId` INTEGER")
            }
        }

        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "xzb.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
                .also { inst = it }
        }
    }
}

object Defaults {
    val categories = listOf(
        Category("e1", "吃饭", emo(0x1F35A), false, 0),
        Category("e2", "学习", emo(0x1F4DA), false, 1),
        Category("e3", "日常", emo(0x1F6CD, 0xFE0F), false, 2),
        Category("e4", "娱乐", emo(0x1F3AE), false, 3),
        Category("e5", "衣服", emo(0x1F455), false, 4),
        Category("e6", "交通", emo(0x1F68C), false, 5),
        Category("e7", "医疗", emo(0x1F48A), false, 6),
        Category("e8", "其他", emo(0x1F4E6), true, 7)
    )

    /** 内置收入分类（首次启动 / 升级后自动补齐） */
    val incomeCategories = listOf(
        Category("i1", "工资", emo(0x1F4B0), false, 0, kind = 1),
        Category("i2", "红包", emo(0x1F9E7), false, 1, kind = 1),
        Category("i3", "兼职", emo(0x1F4BC), false, 2, kind = 1),
        Category("i4", "退款", emo(0x21A9, 0xFE0F), false, 3, kind = 1),
        Category("i9", "其他收入", emo(0x1F4E5), true, 9, kind = 1)
    )

    val emojiChoices = listOf(
        emo(0x1F35A), emo(0x1F4DA), emo(0x1F6CD, 0xFE0F), emo(0x1F3AE),
        emo(0x1F455), emo(0x1F68C), emo(0x1F48A), emo(0x1F3E0),
        emo(0x2615), emo(0x1F381), emo(0x1F9E7), emo(0x1F4B0),
        emo(0x1F4C8), emo(0x2708, 0xFE0F), emo(0x1F431), emo(0x1F4E6),
        emo(0x1F35C), emo(0x1F3A7), emo(0x1F484), emo(0x26BD)
    )
}

val Context.dataStore by preferencesDataStore("xzb_settings")

/** 使用原有的两个偏好键，旧风格和跟随系统在读取时统一回退至浅色。 */
enum class AppTheme(val style: String, val mode: String) {
    PUPPY("puppy", "light"), POCKET("pocket", "light"),
    LIGHT("default", "light"), DARK("default", "dark");

    companion object {
        fun from(style: String?, mode: String?): AppTheme = when (style) {
            PUPPY.style -> PUPPY
            POCKET.style -> POCKET
            null, LIGHT.style -> if (mode == DARK.mode) DARK else LIGHT
            else -> LIGHT
        }
    }
}

enum class SaveSound(val key: String, val label: String) {
    GLASS("glass", "水晶叮"), BELL("bell", "小铜铃"), DROP("drop", "水滴"),
    WOOD("wood", "木鱼"), OFF("off", "关闭音效");

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key } ?: GLASS
    }
}

class SettingsStore(private val ctx: Context) {
    private val MODE = stringPreferencesKey("theme_mode")
    private val ACCENT = stringPreferencesKey("accent")
    private val ART_MOTION = booleanPreferencesKey("art_motion")
    private val SAVE_SOUND = stringPreferencesKey("save_sound")
    private val STYLE = stringPreferencesKey("ui_style")
    private val ORIENT = stringPreferencesKey("screen_orientation")
    private val NICK = stringPreferencesKey("profile_nick")
    private val AVATAR = stringPreferencesKey("profile_avatar")
    private val AVATAR_PATH = stringPreferencesKey("profile_avatar_path")
    private val BAL_ADJ = longPreferencesKey("balance_adjust")
    // 钱包余额锚点：用户填一次「我现在有多少钱」→ 记为基准值与设定时刻，
    // 之后显示余额 = 基准 − 设定时刻之后的支出。收入不记，所以只能靠手动校准。
    private val WALLET_BASE = longPreferencesKey("wallet_base")
    private val WALLET_BASE_AT = longPreferencesKey("wallet_base_at")

    val flow: Flow<AppSettings> = ctx.dataStore.data.map {
        AppSettings(
            theme = AppTheme.from(it[STYLE], it[MODE]),
            accent = it[ACCENT] ?: "blue",
            captureOn = it[CapturePrefs.ON] ?: true,
            captureWx = it[CapturePrefs.WX] ?: true,
            captureAli = it[CapturePrefs.ALI] ?: true,
            lastCap = it[CapturePrefs.LAST] ?: 0L,
            guideSeen = it[CapturePrefs.GUIDE] ?: false,
            artMotion = it[ART_MOTION] ?: true,
            saveSound = SaveSound.from(it[SAVE_SOUND]),
            orientation = it[ORIENT] ?: "portrait",
            nick = it[NICK] ?: "",
            avatar = it[AVATAR] ?: "",
            avatarPath = it[AVATAR_PATH] ?: "",
            balanceAdjust = it[BAL_ADJ] ?: 0L,
            walletBase = it[WALLET_BASE] ?: 0L,
            walletBaseAt = it[WALLET_BASE_AT] ?: 0L
        )
    }

    suspend fun setArtMotion(value: Boolean) { ctx.dataStore.edit { it[ART_MOTION] = value } }
    suspend fun setSaveSound(value: SaveSound) { ctx.dataStore.edit { it[SAVE_SOUND] = value.key } }
    suspend fun setTheme(theme: AppTheme) {
        ctx.dataStore.edit { it[STYLE] = theme.style; it[MODE] = theme.mode }
    }
    suspend fun setAccent(a: String) { ctx.dataStore.edit { it[ACCENT] = a } }
    suspend fun setCaptureOn(v: Boolean) { ctx.dataStore.edit { it[CapturePrefs.ON] = v } }
    suspend fun setCaptureWx(v: Boolean) { ctx.dataStore.edit { it[CapturePrefs.WX] = v } }
    suspend fun setCaptureAli(v: Boolean) { ctx.dataStore.edit { it[CapturePrefs.ALI] = v } }
    suspend fun setGuideSeen(v: Boolean) { ctx.dataStore.edit { it[CapturePrefs.GUIDE] = v } }
    suspend fun setOrientation(v: String) { ctx.dataStore.edit { it[ORIENT] = v } }
    suspend fun setNick(v: String) { ctx.dataStore.edit { it[NICK] = v } }
    suspend fun setAvatar(v: String) { ctx.dataStore.edit { it[AVATAR] = v } }
    suspend fun setAvatarPath(v: String) { ctx.dataStore.edit { it[AVATAR_PATH] = v } }
    suspend fun setBalanceAdjust(v: Long) { ctx.dataStore.edit { it[BAL_ADJ] = v } }

    /** 设定钱包余额基准（分）与设定时刻：之后余额 = 基准 − 设定时刻之后的支出 */
    suspend fun setWalletBalance(base: Long, at: Long) {
        ctx.dataStore.edit { it[WALLET_BASE] = base; it[WALLET_BASE_AT] = at }
    }
    suspend fun clearWalletBalance() {
        ctx.dataStore.edit { it[WALLET_BASE] = 0L; it[WALLET_BASE_AT] = 0L }
    }
}

object CapturePrefs {
    val ON = booleanPreferencesKey("capture_on")
    val WX = booleanPreferencesKey("capture_wechat")
    val ALI = booleanPreferencesKey("capture_alipay")
    val LAST = longPreferencesKey("capture_last")
    val GUIDE = booleanPreferencesKey("guide_seen")

    suspend fun read(ctx: Context): Triple<Boolean, Boolean, Boolean> {
        val p = ctx.dataStore.data.first()
        return Triple(p[ON] ?: true, p[WX] ?: true, p[ALI] ?: true)
    }
}

/**
 * 备份合并（纯函数，便于单元测试）：
 * - 有 uid 的条目按 uid 判重
 * - 旧备份没有 uid → 用「发生时间+金额+备注+分类」生成稳定指纹，重复导入同样能识别
 * - 同金额同时间但备注不同的两笔，指纹不同，都会被保留（不会误合并合法交易）
 */
fun mergeBackup(existingUids: Set<String>, incoming: List<BackupTx>): Pair<List<Tx>, Int> {
    val seen = HashSet<String>(existingUids)
    val out = ArrayList<Tx>(incoming.size)
    var skipped = 0
    incoming.forEach { t ->
        val uid = t.uid.ifBlank { legacyUidOf(t) }
        if (!seen.add(uid)) { skipped++; return@forEach }
        out.add(
            Tx(
                catId = t.catId,
                amount = t.amount,
                note = t.note,
                at = t.at,
                created = if (t.created > 0) t.created else t.at,
                updated = t.updated,
                src = t.src,
                uid = uid
            )
        )
    }
    return out to skipped
}

/** 旧版备份没有 uid：生成 32 位稳定指纹（MD5，与 uid 同格式），同一笔重复导入指纹不变 */
fun legacyUidOf(t: BackupTx): String {
    val raw = t.at.toString() + "|" + t.amount + "|" + t.note + "|" + t.catId
    val md = java.security.MessageDigest.getInstance("MD5")
    return md.digest(raw.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

data class AppSettings(
    val theme: AppTheme = AppTheme.LIGHT,
    val accent: String = "blue",
    val captureOn: Boolean = true,
    val captureWx: Boolean = true,
    val captureAli: Boolean = true,
    val lastCap: Long = 0L,
    val guideSeen: Boolean = false,
    val artMotion: Boolean = true,
    val saveSound: SaveSound = SaveSound.GLASS,
    /** 屏幕方向："portrait" 固定竖屏（默认）/ "auto" 跟随系统 */
    val orientation: String = "portrait",
    /** 昵称 / 头像 emoji（「我的」页） */
    val nick: String = "",
    val avatar: String = "",
    /** 相册头像的本地绝对路径（为空则用 emoji 头像） */
    val avatarPath: String = "",
    /** 剩余资产的人工校正量（分）：只在「我的」页加总，不动任何账单 */
    val balanceAdjust: Long = 0L,
    /** 钱包余额基准（分）：用户填的真实余额；0 且 walletBaseAt=0 表示从未设置 */
    val walletBase: Long = 0L,
    /** 设定钱包余额的时刻（毫秒）：只有此后的支出从余额里扣 */
    val walletBaseAt: Long = 0L
)

@Serializable
data class BackupCat(val id: String, val name: String, val icon: String, val locked: Boolean = false, val sort: Int = 0)

@Serializable
data class BackupTx(
    val id: Long = 0,
    val catId: String,
    val amount: Long,
    val note: String = "",
    val at: Long,
    val created: Long = 0L,
    val updated: Long? = null,
    val src: Int = 0,
    /** 跨设备唯一标识；旧备份没有这个字段，导入时按 at+amount+note 生成稳定指纹 */
    val uid: String = "",
    /** 0=支出 1=收入；旧备份默认支出 */
    val type: Int = 0
)

@Serializable
data class Backup(val app: String = "小账本", val schema: Int = 1, val exportedAt: String = "", val categories: List<BackupCat> = emptyList(), val transactions: List<BackupTx> = emptyList())

sealed interface ExpenseSave {
    data object Ready : ExpenseSave
    data object Writing : ExpenseSave
    data class Saved(val id: Long, val amount: Long, val edited: Boolean, val count: Int = 1) : ExpenseSave
    data object Failed : ExpenseSave
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDb.get(app)
    private val dao = db.dao()
    private val store = SettingsStore(app)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val settings = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val txs = dao.txFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val cats = dao.catFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val pendings = dao.pendingFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            if (dao.catCount() == 0) dao.insertCats(Defaults.categories)
            // 升级上来的老库没有收入分类，补一份
            if (dao.catCountOfKind(1) == 0) dao.insertCats(Defaults.incomeCategories)
        }
    }

    // 表单唯一写入通道：配置变化时由新界面继续观察，不捕获已销毁的 Activity。
    private val saving = MutableStateFlow<ExpenseSave>(ExpenseSave.Ready)
    val expenseSave = saving.asStateFlow()
    internal val receipts = SaveReceipts()
    internal val deleteFeedback = DeleteFeedback()
    private val pendingWrites = MutableStateFlow(0)
    internal val pendingWriteCount = pendingWrites.asStateFlow()

    fun acknowledgeSave() {
        if (saving.value != ExpenseSave.Writing) saving.value = ExpenseSave.Ready
    }

    fun saveExpense(id: Long?, catId: String, amount: Long, note: String, at: Long) {
        if (!saving.compareAndSet(ExpenseSave.Ready, ExpenseSave.Writing)) return
        viewModelScope.launch {
            val result = try {
                require(amount > 0 && catId.isNotBlank())
                val now = System.currentTimeMillis()
                val saved = if (id == null) {
                    dao.insertTx(Tx(catId = catId, amount = amount, note = note, at = at, created = now))
                } else {
                    check(dao.editExpense(id, catId, amount, note, at, now) == 1)
                    id
                }
                ExpenseSave.Saved(saved, amount, id != null)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                ExpenseSave.Failed
            }
            saving.value = result
            if (result is ExpenseSave.Saved) receipts.enqueue(result, fromForm = true)
        }
    }

    fun deleteTx(t: Tx) {
        viewModelScope.launch {
            try {
                deleteFeedback.delete { dao.softDeleteTx(t.id, System.currentTimeMillis()) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.e("DeleteFeedback", "账单删除失败", error)
                android.widget.Toast.makeText(getApplication(), "删除失败，请重试", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun addCat(name: String, icon: String, kind: Int = 0) {
        viewModelScope.launch {
            val next = (cats.value.filter { it.kind == kind }.maxOfOrNull { it.sort } ?: 0) + 1
            val now = System.currentTimeMillis()
            dao.insertCats(listOf(Category("c" + now, name, icon, false, next, updatedAt = now, kind = kind)))
        }
    }

    fun saveCat(c: Category) {
        viewModelScope.launch { dao.updateCat(c.copy(updatedAt = System.currentTimeMillis())) }
    }

    fun deleteCat(c: Category) {
        viewModelScope.launch {
            val other = cats.value.firstOrNull { it.locked } ?: return@launch
            dao.reassign(c.id, other.id)
            // 软删除：分类行保留做墓碑（否则换机同步后会被别的设备「复活」）
            dao.softDeleteCat(c.id, System.currentTimeMillis())
        }
    }

    fun setArtMotion(value: Boolean) { viewModelScope.launch { store.setArtMotion(value) } }
    fun setSaveSound(value: SaveSound) { viewModelScope.launch { store.setSaveSound(value) } }
    fun setTheme(theme: AppTheme) { viewModelScope.launch { store.setTheme(theme) } }
    fun setAccent(a: String) { viewModelScope.launch { store.setAccent(a) } }
    // 等偏好写入后再决定是否启动，避免开关已关闭却继续读取或拉起常驻服务。
    private fun updateCapture(change: suspend () -> Unit) {
        viewModelScope.launch {
            change()
            val ctx = getApplication<Application>()
            val (on, wx, ali) = CapturePrefs.read(ctx)
            if (on && (wx || ali) && CaptureService.listenerEnabled(ctx)) {
                CaptureService.ensureRunning(ctx)
                CaptureService.sweepNow()
            } else CaptureService.stopNow(ctx)
        }
    }

    fun setCaptureOn(v: Boolean) = updateCapture { store.setCaptureOn(v) }
    fun setCaptureWx(v: Boolean) = updateCapture { store.setCaptureWx(v) }
    fun setCaptureAli(v: Boolean) = updateCapture { store.setCaptureAli(v) }
    fun setGuideSeen(v: Boolean) { viewModelScope.launch { store.setGuideSeen(v) } }
    fun setOrientation(v: String) { viewModelScope.launch { store.setOrientation(v) } }
    fun setNick(v: String) { viewModelScope.launch { store.setNick(v) } }
    fun setAvatar(v: String) { viewModelScope.launch { store.setAvatar(v) } }
    fun setAvatarPath(v: String) { viewModelScope.launch { store.setAvatarPath(v) } }
    fun setBalanceAdjust(v: Long) { viewModelScope.launch { store.setBalanceAdjust(v) } }
    fun setWalletBalance(base: Long, at: Long) { viewModelScope.launch { store.setWalletBalance(base, at) } }
    fun clearWalletBalance() { viewModelScope.launch { store.clearWalletBalance() } }

    fun discardPending(p: Pending) {
        viewModelScope.launch { dao.deletePending(p) }
    }

    fun restorePending(p: Pending) {
        viewModelScope.launch { dao.insertPending(p) }
    }

    suspend fun previewBills(source: BillCsvResult) = withContext(Dispatchers.Default) {
        prepareReview(source, dao.catFlow().first(), dao.pendingFlow().first(), dao.txFlow().first(),
            dao.billSignals().toSet(), System.currentTimeMillis())
    }

    suspend fun enqueueBills(selected: List<ReviewItem>): Int = db.withTransaction {
        val now = System.currentTimeMillis()
        selected.count { item ->
            dao.acceptCaptured(item.pending.copy(created = now), Signal(item.key, now))
        }
    }

    // 事务内只统计实际插入的账单，提交后再发回执。重复点击、跳过和回滚都不会误报成功。
    private fun postPendings(write: suspend InsertedBills.() -> Unit) {
        viewModelScope.launch {
            pendingWrites.value++
            val inserted = InsertedBills()
            try {
                db.withTransaction { inserted.write() }
                inserted.result()?.let { receipts.enqueue(it) }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                android.widget.Toast.makeText(getApplication(), "入账失败，请返回待确认列表重试", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                pendingWrites.value--
            }
        }
    }

    fun confirmPending(p: Pending, catId: String, amount: Long, note: String, at: Long = p.at) {
        if (amount <= 0L || at <= 0L) return
        postPendings {
            if (dao.pendingById(p.id) != p) return@postPendings
            val expenses = dao.catFlow().first().filter { it.kind == 0 }
            val category = expenses.firstOrNull { it.id == catId } ?: expenses.firstOrNull { it.locked } ?: Defaults.categories.last()
            val id = dao.insertTx(Tx(catId = category.id, amount = amount, note = note, at = at, created = System.currentTimeMillis(), src = 1))
            dao.deletePending(p)
            add(id, amount)
        }
    }

    fun confirmAllPendings(list: List<Pending>) {
        postPendings {
            val current = dao.pendingFlow().first()
            val risky = suspectIds(current, dao.txFlow().first())
            val snapshot = current.associateBy { it.id }
            val expenseCats = dao.catFlow().first().filter { it.kind == 0 }
            val fallback = expenseCats.firstOrNull { it.locked } ?: Defaults.categories.last()
            list.distinctBy { it.id }.forEach { p ->
                if (snapshot[p.id] != p || p.id in risky || p.amount <= 0L || p.at <= 0L) return@forEach
                val catOk = expenseCats.any { it.id == p.catId }
                val id = dao.insertTx(Tx(catId = if (catOk) p.catId else fallback.id, amount = p.amount, note = p.merchant, at = p.at, created = System.currentTimeMillis(), src = 1))
                dao.deletePending(p)
                add(id, p.amount)
            }
        }
    }

    fun testCapture() {
        viewModelScope.launch {
            val list = cats.value.ifEmpty { dao.catFlow().first() }
            val now = System.currentTimeMillis()
            val merchant = "罗森便利店（测试）"
            dao.insertPending(
                Pending(channel = "wechat", amount = 1880, merchant = merchant, catId = com.catjiang.xiaozhangben.capture.Rules.suggest(list, merchant), at = now, created = now)
            )
        }
    }

    suspend fun exportJson(): String {
        val b = Backup(
            exportedAt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.CHINA).format(java.util.Date()),
            categories = cats.value.map { BackupCat(it.id, it.name, it.icon, it.locked, it.sort) },
            transactions = txs.value.map { BackupTx(it.id, it.catId, it.amount, it.note, it.at, it.created, it.updated, it.src, it.uid, it.type) }
        )
        return json.encodeToString(Backup.serializer(), b)
    }

    suspend fun importJson(text: String): Pair<Int, Int> {
        val b = json.decodeFromString(Backup.serializer(), text)
        val saved = db.withTransaction {
            val existingCats = dao.catFlow().first().map { it.id }.toSet()
            val newCats = b.categories.filter { it.id !in existingCats }
                .map { Category(it.id, it.name, it.icon, it.locked, it.sort) }
            if (newCats.isNotEmpty()) dao.insertCats(newCats)
            val (newTx, _) = mergeBackup(dao.txUids().toSet(), b.transactions)
            val inserted = InsertedBills()
            if (newTx.isNotEmpty()) dao.insertTxIgnore(newTx).forEachIndexed { index, id ->
                inserted.add(id, newTx[index].amount)
            }
            inserted.result()
        }
        if (saved != null) receipts.enqueue(saved)
        val added = saved?.count ?: 0
        return added to (b.transactions.size - added)
    }
}
