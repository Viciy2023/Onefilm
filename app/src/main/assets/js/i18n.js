/* 扫码配置页多语言：跟随手机浏览器语言，不依赖 App 设置 */
(function () {
  var DICT = {
    'zh-CN': {
      'diag.section': '3、诊断与配置迁移',
      'diag.note': '下载已脱敏的本机诊断日志包（一次性链接，5 分钟内有效），便于反馈问题。',
      'diag.download': '下载本机诊断日志',
      'diag.fail': '导出诊断包失败，请稍后重试',
      'bundle.open': '导出非敏感配置包（JSON）',
      'push.ok': '已发送到当前设备', 'push.fail': '推送失败',
      'action.searchOk': '已发送远程搜索', 'action.pushOk': '已发送播放链接', 'action.danmakuOk': '弹幕已发送',
      'doc.title': '影视',
      'nav.search': '搜索', 'nav.push': '推送', 'nav.danmaku': '弹幕', 'nav.settings': '设置', 'nav.local': '本地', 'nav.control': '播放控制',
      'ai.unsupported': '当前设备版本不支持 AI 翻译配置',
      'control.play': '播放', 'control.pause': '暂停', 'control.prev': '上一集', 'control.next': '下一集', 'control.stop': '停止', 'control.speed': '倍速',
      'control.idle': '当前未在播放', 'control.loadFailed': '无法读取播放状态',
      'control.state.playing': '正在播放', 'control.state.paused': '已暂停', 'control.state.buffering': '缓冲中', 'control.state.stopped': '已停止',
      'search.ph': '请输入关键字…',
      'push.ph': '请输入播放网址…',
      'danmaku.mode.scroll': '滚动', 'danmaku.mode.top': '顶部', 'danmaku.mode.bottom': '底部', 'danmaku.mode.reverse': '反向',
      'danmaku.size.small': '小', 'danmaku.size.default': '默认', 'danmaku.size.large': '大',
      'danmaku.ph': '请输入弹幕内容…',
      'settings.name.ph': '名称', 'settings.config.ph': '配置',
      'settings.section.api': '1、接口配置',
      'settings.section.api.note': '点播接口 / 直播接口 / 壁纸接口 / 弹幕接口 / EPG 接口的通用配置项。推送前必须先在 App 里打开对应的配置页（点播接口 / 直播接口 / 壁纸接口 / 弹幕接口 / EPG 接口）并扫码进入本页，推送才会落到该配置项。',
      'settings.section.ai': '2、AI 翻译配置',
      'ai.title': 'AI 翻译服务（AI 字幕）',
      'ai.mtran.url.ph': 'MTranServer 地址（http://ip:8989）',
      'ai.mtran.key.ph': 'MTranServer Key（可留空）',
      'ai.mtran.push': '推送 MTranServer',
      'ai.llm.url.ph': '大模型接口地址（https://api.deepseek.com）',
      'ai.llm.key.ph': 'API Key', 'ai.llm.model.ph': '模型', 'ai.llm.push': '推送大模型',
      'action.confirm': '确定', 'action.send': '发送', 'action.cancel': '取消', 'action.use': '使用', 'action.close': '关闭',
      'file.upload': '上传文件', 'file.newFolder': '新建文件夹', 'file.path': '本地路径',
      'file.uploadTitle': '确认上传？', 'file.newFolder.ph': '请输入文件夹名称…',
      'file.newFolderTitle': '新建文件夹', 'file.delFolderTitle': '删除文件夹', 'file.delFileTitle': '删除文件',
      'file.delete': '删除', 'file.confirmDelete': '是否删除 ',
      'err.badResponse': '响应格式错误', 'err.noStorage': '可能没有存储权限',
      'err.loadFailed': '加载失败', 'err.uploadFailed': '上传失败',
      'err.createFailed': '新建失败', 'err.deleteFailed': '删除失败'
    },
    'zh-TW': {
      'diag.section': '3、診斷與設定遷移',
      'diag.note': '下載已脫敏的本機診斷日誌包（一次性連結，5 分鐘內有效），方便回報問題。',
      'diag.download': '下載本機診斷日誌',
      'diag.fail': '匯出診斷包失敗，請稍後重試',
      'bundle.open': '匯出非敏感設定包（JSON）',
      'push.ok': '已傳送到目前裝置', 'push.fail': '推送失敗',
      'action.searchOk': '已送出遠端搜尋', 'action.pushOk': '已送出播放網址', 'action.danmakuOk': '彈幕已送出',
      'doc.title': '影視',
      'nav.search': '搜尋', 'nav.push': '推送', 'nav.danmaku': '彈幕', 'nav.settings': '設定', 'nav.local': '本地', 'nav.control': '播放控制',
      'ai.unsupported': '目前裝置版本不支援 AI 翻譯設定',
      'control.play': '播放', 'control.pause': '暫停', 'control.prev': '上一集', 'control.next': '下一集', 'control.stop': '停止', 'control.speed': '倍速',
      'control.idle': '目前未在播放', 'control.loadFailed': '無法讀取播放狀態',
      'control.state.playing': '正在播放', 'control.state.paused': '已暫停', 'control.state.buffering': '緩衝中', 'control.state.stopped': '已停止',
      'search.ph': '請輸入關鍵字…',
      'push.ph': '請輸入播放網址…',
      'danmaku.mode.scroll': '滾動', 'danmaku.mode.top': '頂部', 'danmaku.mode.bottom': '底部', 'danmaku.mode.reverse': '反向',
      'danmaku.size.small': '小', 'danmaku.size.default': '預設', 'danmaku.size.large': '大',
      'danmaku.ph': '請輸入彈幕內容…',
      'settings.name.ph': '名稱', 'settings.config.ph': '配置',
      'settings.section.api': '1、介面設定',
      'settings.section.api.note': '點播介面 / 直播介面 / 壁紙介面 / 彈幕介面 / EPG 介面的通用設定項。推送前必須先在 App 裡開啟對應的設定頁（點播介面 / 直播介面 / 壁紙介面 / 彈幕介面 / EPG 介面）並掃碼進入本頁，推送才會套用到該設定項。',
      'settings.section.ai': '2、AI 翻譯設定',
      'ai.title': 'AI 翻譯服務（AI 字幕）',
      'ai.mtran.url.ph': 'MTranServer 位址（http://ip:8989）',
      'ai.mtran.key.ph': 'MTranServer Key（可留空）',
      'ai.mtran.push': '推送 MTranServer',
      'ai.llm.url.ph': '大模型介面位址（https://api.deepseek.com）',
      'ai.llm.key.ph': 'API Key', 'ai.llm.model.ph': '模型', 'ai.llm.push': '推送大模型',
      'action.confirm': '確定', 'action.send': '發送', 'action.cancel': '取消', 'action.use': '使用', 'action.close': '關閉',
      'file.upload': '上傳檔案', 'file.newFolder': '新增資料夾', 'file.path': '本地路徑',
      'file.uploadTitle': '確認上傳？', 'file.newFolder.ph': '請輸入資料夾名稱…',
      'file.newFolderTitle': '新增資料夾', 'file.delFolderTitle': '刪除資料夾', 'file.delFileTitle': '刪除檔案',
      'file.delete': '刪除', 'file.confirmDelete': '是否刪除 ',
      'err.badResponse': '回應格式錯誤', 'err.noStorage': '可能沒有存儲權限',
      'err.loadFailed': '載入失敗', 'err.uploadFailed': '上傳失敗',
      'err.createFailed': '新增失敗', 'err.deleteFailed': '刪除失敗'
    },
    'en': {
      'diag.section': '3. Diagnostics & migration',
      'diag.note': 'Download a sanitized diagnostic bundle (one-time link, valid for 5 minutes).',
      'diag.download': 'Download diagnostics',
      'diag.fail': 'Failed to export diagnostics, please retry',
      'bundle.open': 'Export non-sensitive config bundle (JSON)',
      'push.ok': 'Sent to the current device', 'push.fail': 'Push failed',
      'action.searchOk': 'Remote search sent', 'action.pushOk': 'Playback URL sent', 'action.danmakuOk': 'Danmaku sent',
      'doc.title': 'OneFilm Remote',
      'nav.search': 'Search', 'nav.push': 'Push', 'nav.danmaku': 'Danmaku', 'nav.settings': 'Settings', 'nav.local': 'Files', 'nav.control': 'Control',
      'ai.unsupported': 'AI translation config is not supported on this device version',
      'control.play': 'Play', 'control.pause': 'Pause', 'control.prev': 'Previous', 'control.next': 'Next', 'control.stop': 'Stop', 'control.speed': 'Speed',
      'control.idle': 'Not playing', 'control.loadFailed': 'Unable to read playback status',
      'control.state.playing': 'Playing', 'control.state.paused': 'Paused', 'control.state.buffering': 'Buffering', 'control.state.stopped': 'Stopped',
      'search.ph': 'Enter a keyword…',
      'push.ph': 'Enter a playback URL…',
      'danmaku.mode.scroll': 'Scroll', 'danmaku.mode.top': 'Top', 'danmaku.mode.bottom': 'Bottom', 'danmaku.mode.reverse': 'Reverse',
      'danmaku.size.small': 'Small', 'danmaku.size.default': 'Default', 'danmaku.size.large': 'Large',
      'danmaku.ph': 'Enter danmaku text…',
      'settings.name.ph': 'Name', 'settings.config.ph': 'Config',
      'settings.section.api': '1. Interface config',
      'settings.section.api.note': 'Shared settings for VOD / live / wallpaper / danmaku / EPG interfaces. Open the matching page in the app first (VOD / live / wallpaper / danmaku / EPG), then scan the QR to open this page — the pushed value is applied to that entry.',
      'settings.section.ai': '2. AI translation config',
      'ai.title': 'AI translation (AI subtitles)',
      'ai.mtran.url.ph': 'MTranServer URL (http://ip:8989)',
      'ai.mtran.key.ph': 'MTranServer key (optional)',
      'ai.mtran.push': 'Push MTranServer',
      'ai.llm.url.ph': 'LLM endpoint (https://api.deepseek.com)',
      'ai.llm.key.ph': 'API key', 'ai.llm.model.ph': 'Model', 'ai.llm.push': 'Push LLM',
      'action.confirm': 'OK', 'action.send': 'Send', 'action.cancel': 'Cancel', 'action.use': 'Use', 'action.close': 'Close',
      'file.upload': 'Upload file', 'file.newFolder': 'New folder', 'file.path': 'Local path',
      'file.uploadTitle': 'Upload?', 'file.newFolder.ph': 'Enter a folder name…',
      'file.newFolderTitle': 'New folder', 'file.delFolderTitle': 'Delete folder', 'file.delFileTitle': 'Delete file',
      'file.delete': 'Delete', 'file.confirmDelete': 'Delete ',
      'err.badResponse': 'Unexpected response', 'err.noStorage': 'Storage permission may be missing',
      'err.loadFailed': 'Load failed', 'err.uploadFailed': 'Upload failed',
      'err.createFailed': 'Create failed', 'err.deleteFailed': 'Delete failed'
    },
    'th': {
      'diag.section': '3. การวินิจฉัยและการย้ายการตั้งค่า',
      'diag.note': 'ดาวน์โหลดชุดบันทึกการวินิจฉัยที่ปกปิดข้อมูลลับ (ลิงก์ครั้งเดียว มีผล 5 นาที)',
      'diag.download': 'ดาวน์โหลดบันทึกการวินิจฉัย',
      'diag.fail': 'ส่งออกข้อมูลการวินิจฉัยไม่สำเร็จ โปรดลองอีกครั้ง',
      'bundle.open': 'ส่งออกชุดการตั้งค่าที่ไม่ใช่ข้อมูลลับ (JSON)',
      'push.ok': 'ส่งไปยังอุปกรณ์ปัจจุบันแล้ว', 'push.fail': 'ส่งไม่สำเร็จ',
      'action.searchOk': 'ส่งคำค้นหาแล้ว', 'action.pushOk': 'ส่ง URL เล่นแล้ว', 'action.danmakuOk': 'ส่งแดนมากุแล้ว',
      'doc.title': 'OneFilm รีโมท',
      'nav.search': 'ค้นหา', 'nav.push': 'ส่ง', 'nav.danmaku': 'แดนมากุ', 'nav.settings': 'ตั้งค่า', 'nav.local': 'ไฟล์', 'nav.control': 'ควบคุม',
      'ai.unsupported': 'เวอร์ชันอุปกรณ์นี้ไม่รองรับการตั้งค่าการแปล AI',
      'control.play': 'เล่น', 'control.pause': 'หยุดชั่วคราว', 'control.prev': 'ก่อนหน้า', 'control.next': 'ถัดไป', 'control.stop': 'หยุด', 'control.speed': 'ความเร็ว',
      'control.idle': 'ยังไม่ได้เล่น', 'control.loadFailed': 'อ่านสถานะการเล่นไม่ได้',
      'control.state.playing': 'กำลังเล่น', 'control.state.paused': 'หยุดชั่วคราว', 'control.state.buffering': 'กำลังบัฟเฟอร์', 'control.state.stopped': 'หยุดแล้ว',
      'search.ph': 'ป้อนคำค้นหา…',
      'push.ph': 'ป้อน URL สำหรับเล่น…',
      'danmaku.mode.scroll': 'เลื่อน', 'danmaku.mode.top': 'ด้านบน', 'danmaku.mode.bottom': 'ด้านล่าง', 'danmaku.mode.reverse': 'ย้อนกลับ',
      'danmaku.size.small': 'เล็ก', 'danmaku.size.default': 'ค่าเริ่มต้น', 'danmaku.size.large': 'ใหญ่',
      'danmaku.ph': 'ป้อนข้อความแดนมากุ…',
      'settings.name.ph': 'ชื่อ', 'settings.config.ph': 'การตั้งค่า',
      'settings.section.api': '1. ตั้งค่าอินเทอร์เฟซ',
      'settings.section.api.note': 'การตั้งค่าร่วมของอินเทอร์เฟซ VOD / ทีวีสด / วอลเปเปอร์ / แดนมากุ / EPG ก่อนส่งต้องเปิดหน้าที่ตรงกันในแอป (VOD / ทีวีสด / วอลเปเปอร์ / แดนมากุ / EPG) แล้วสแกน QR เข้าหน้านี้ ค่าที่ส่งจึงจะถูกนำไปใช้',
      'settings.section.ai': '2. ตั้งค่าการแปล AI',
      'ai.title': 'บริการแปล AI (คำบรรยาย AI)',
      'ai.mtran.url.ph': 'ที่อยู่ MTranServer (http://ip:8989)',
      'ai.mtran.key.ph': 'MTranServer Key (ไม่บังคับ)',
      'ai.mtran.push': 'ส่ง MTranServer',
      'ai.llm.url.ph': 'ที่อยู่ LLM (https://api.deepseek.com)',
      'ai.llm.key.ph': 'API Key', 'ai.llm.model.ph': 'โมเดล', 'ai.llm.push': 'ส่งโมเดล',
      'action.confirm': 'ตกลง', 'action.send': 'ส่ง', 'action.cancel': 'ยกเลิก', 'action.use': 'ใช้', 'action.close': 'ปิด',
      'file.upload': 'อัปโหลดไฟล์', 'file.newFolder': 'สร้างโฟลเดอร์', 'file.path': 'เส้นทางในเครื่อง',
      'file.uploadTitle': 'ยืนยันอัปโหลด?', 'file.newFolder.ph': 'ป้อนชื่อโฟลเดอร์…',
      'file.newFolderTitle': 'สร้างโฟลเดอร์', 'file.delFolderTitle': 'ลบโฟลเดอร์', 'file.delFileTitle': 'ลบไฟล์',
      'file.delete': 'ลบ', 'file.confirmDelete': 'ลบ ',
      'err.badResponse': 'รูปแบบการตอบกลับไม่ถูกต้อง', 'err.noStorage': 'อาจไม่มีสิทธิ์จัดเก็บ',
      'err.loadFailed': 'โหลดไม่สำเร็จ', 'err.uploadFailed': 'อัปโหลดไม่สำเร็จ',
      'err.createFailed': 'สร้างไม่สำเร็จ', 'err.deleteFailed': 'ลบไม่สำเร็จ'
    },
    'vi': {
      'diag.section': '3. Chẩn đoán & chuyển cấu hình',
      'diag.note': 'Tải gói nhật ký chẩn đoán đã ẩn thông tin nhạy cảm (liên kết một lần, hiệu lực 5 phút).',
      'diag.download': 'Tải nhật ký chẩn đoán',
      'diag.fail': 'Xuất gói chẩn đoán thất bại, vui lòng thử lại',
      'bundle.open': 'Xuất gói cấu hình không chứa bí mật (JSON)',
      'push.ok': 'Đã gửi tới thiết bị hiện tại', 'push.fail': 'Gửi thất bại',
      'action.searchOk': 'Đã gửi từ khóa tìm kiếm', 'action.pushOk': 'Đã gửi liên kết phát', 'action.danmakuOk': 'Đã gửi danmaku',
      'doc.title': 'OneFilm Remote',
      'nav.search': 'Tìm kiếm', 'nav.push': 'Đẩy', 'nav.danmaku': 'Danmaku', 'nav.settings': 'Cài đặt', 'nav.local': 'Tệp', 'nav.control': 'Điều khiển',
      'ai.unsupported': 'Phiên bản thiết bị này không hỗ trợ cấu hình dịch AI',
      'control.play': 'Phát', 'control.pause': 'Tạm dừng', 'control.prev': 'Trước', 'control.next': 'Tiếp', 'control.stop': 'Dừng', 'control.speed': 'Tốc độ',
      'control.idle': 'Chưa phát nội dung', 'control.loadFailed': 'Không thể đọc trạng thái phát',
      'control.state.playing': 'Đang phát', 'control.state.paused': 'Đã tạm dừng', 'control.state.buffering': 'Đang đệm', 'control.state.stopped': 'Đã dừng',
      'search.ph': 'Nhập từ khóa…',
      'push.ph': 'Nhập URL phát…',
      'danmaku.mode.scroll': 'Cuộn', 'danmaku.mode.top': 'Trên', 'danmaku.mode.bottom': 'Dưới', 'danmaku.mode.reverse': 'Ngược',
      'danmaku.size.small': 'Nhỏ', 'danmaku.size.default': 'Mặc định', 'danmaku.size.large': 'Lớn',
      'danmaku.ph': 'Nhập nội dung danmaku…',
      'settings.name.ph': 'Tên', 'settings.config.ph': 'Cấu hình',
      'settings.section.api': '1. Cấu hình giao diện',
      'settings.section.api.note': 'Mục cấu hình dùng chung cho giao diện VOD / truyền hình trực tiếp / hình nền / danmaku / EPG. Trước khi đẩy, hãy mở đúng trang trong App (VOD / trực tiếp / hình nền / danmaku / EPG) rồi quét mã QR vào trang này, giá trị mới được áp dụng.',
      'settings.section.ai': '2. Cấu hình dịch AI',
      'ai.title': 'Dịch AI (phụ đề AI)',
      'ai.mtran.url.ph': 'Địa chỉ MTranServer (http://ip:8989)',
      'ai.mtran.key.ph': 'MTranServer Key (có thể để trống)',
      'ai.mtran.push': 'Đẩy MTranServer',
      'ai.llm.url.ph': 'Địa chỉ LLM (https://api.deepseek.com)',
      'ai.llm.key.ph': 'API Key', 'ai.llm.model.ph': 'Mô hình', 'ai.llm.push': 'Đẩy mô hình',
      'action.confirm': 'OK', 'action.send': 'Gửi', 'action.cancel': 'Hủy', 'action.use': 'Dùng', 'action.close': 'Đóng',
      'file.upload': 'Tải tệp lên', 'file.newFolder': 'Tạo thư mục', 'file.path': 'Đường dẫn cục bộ',
      'file.uploadTitle': 'Xác nhận tải lên?', 'file.newFolder.ph': 'Nhập tên thư mục…',
      'file.newFolderTitle': 'Tạo thư mục', 'file.delFolderTitle': 'Xóa thư mục', 'file.delFileTitle': 'Xóa tệp',
      'file.delete': 'Xóa', 'file.confirmDelete': 'Xóa ',
      'err.badResponse': 'Phản hồi sai định dạng', 'err.noStorage': 'Có thể thiếu quyền lưu trữ',
      'err.loadFailed': 'Tải thất bại', 'err.uploadFailed': 'Tải lên thất bại',
      'err.createFailed': 'Tạo thất bại', 'err.deleteFailed': 'Xóa thất bại'
    }
  };

  function detect() {
    var list = (navigator.languages && navigator.languages.length)
      ? navigator.languages
      : [navigator.language || 'en'];
    for (var i = 0; i < list.length; i++) {
      var tag = String(list[i] || '').toLowerCase();
      if (tag.indexOf('zh') === 0) {
        if (tag.indexOf('hant') >= 0 || tag.indexOf('tw') >= 0 || tag.indexOf('hk') >= 0 || tag.indexOf('mo') >= 0) {
          return 'zh-TW';
        }
        return 'zh-CN';
      }
      if (tag.indexOf('th') === 0) return 'th';
      if (tag.indexOf('vi') === 0) return 'vi';
      if (tag.indexOf('en') === 0) return 'en';
    }
    return 'en';
  }

  var locale = detect();
  window.APP_LOCALE = locale;

  window.t = function (key) {
    var table = DICT[locale] || DICT.en;
    if (table[key] != null) return table[key];
    if (DICT['zh-CN'][key] != null) return DICT['zh-CN'][key];
    return key;
  };

  window.applyI18n = function () {
    document.documentElement.lang = locale;
    document.title = window.t('doc.title');
    var nodes = document.querySelectorAll('[data-i18n]');
    for (var i = 0; i < nodes.length; i++) {
      nodes[i].textContent = window.t(nodes[i].getAttribute('data-i18n'));
    }
    var phs = document.querySelectorAll('[data-i18n-ph]');
    for (var j = 0; j < phs.length; j++) {
      phs[j].placeholder = window.t(phs[j].getAttribute('data-i18n-ph'));
    }
  };

  window.addEventListener('DOMContentLoaded', window.applyI18n);
})();
