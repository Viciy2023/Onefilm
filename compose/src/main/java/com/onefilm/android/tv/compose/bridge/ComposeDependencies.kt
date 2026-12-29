package com.onefilm.android.tv.compose.bridge

object ComposeDependencies {
    lateinit var homeDataSource: HomeDataSource
    lateinit var detailDataSource: DetailDataSource
    lateinit var categoryDataSource: CategoryDataSource
    lateinit var searchDataSource: SearchDataSource
    lateinit var searchMetaDataSource: SearchMetaDataSource
    lateinit var libraryDataSource: LibraryDataSource
    lateinit var favoriteStore: FavoriteStore
    lateinit var sourceDataSource: SourceDataSource
    lateinit var playbackResolver: PlaybackResolver
    lateinit var parseEngine: ParseEngine
    lateinit var subtitleRepository: SubtitleRepository
    lateinit var playbackHistoryStore: PlaybackHistoryStore
    lateinit var danmakuDataSource: DanmakuDataSource
    lateinit var legacyPlayerFactory: LegacyPlayerFactory
    lateinit var settingsDataSource: SettingsDataSource
    lateinit var liveLauncher: LiveLauncher
    lateinit var externalIntentHandler: ExternalIntentHandler
    lateinit var netdiskDataSource: NetdiskDataSource
    lateinit var updateDataSource: UpdateDataSource
    /** 宿主注册的手动检查结果回传（设置页点「立即检查更新」时弹宿主更新框）。 */
    var manualUpdateResultHandler: ((UpdateInfo?) -> Unit)? = null
    /** 跳转到 AI 字幕设置页的回调（由宿主注入，支持手机底部设置 Tab 或 TV 设置路由）。 */
    var aiSettingsOpener: (() -> Unit)? = null
    /** 请求 TV/LITE 设置页切到的目标分类索引（消费后清空，纯 Compose 状态兼容 PC）。 */
    val pendingSettingsCategory = androidx.compose.runtime.mutableStateOf<Int?>(null)
    var dlnaDataSource: DlnaDataSource? = null
    var fileLauncher: FileLauncher? = null
    /** 打开接口下发的网页（配置中心这类站点的动作项）。 */
    var webPageLauncher: WebPageLauncher? = null
    /** 配置中心网盘面板的动作接口（扫码登录 / 清除 Cookie）。 */
    var panConfigActions: PanConfigActions? = null
    /** AI 字幕（实时语音识别 + 翻译）；LITE 不注入，保持 null。 */
    var aiSubtitle: AiSubtitleBridge? = null
    /** AI 字幕模型下载；LITE 不注入，保持 null。 */
    var aiModel: AiModelBridge? = null
    /** S3：TVOS UI 只读数据出口（DoH / 壁纸 / 模型 / 网盘空间）。 */
    var tvosCatalog: TvosCatalog? = null
    /** 局域网同步落库后递增，驱动历史/收藏页 LaunchedEffect 自动重载刷新。 */
    @JvmField
    val libraryRevision = androidx.compose.runtime.mutableIntStateOf(0)
    var lanSyncLocalSnapshotJsonProvider: (() -> String)? = null
    var lanSyncReceiveSnapshotJson: ((String) -> Unit)? = null
    /** 打开网盘文件浏览（宿主负责导航；参数为空间 id，null 表示空间列表）。 */
    var openNetdisk: ((Int?) -> Unit)? = null
    /** 调试专用：地址二屏只读字段模式（手机输入法会抢焦点，S11 前删除）。 */
    var tvosAddressReadOnly: Boolean = false
}
