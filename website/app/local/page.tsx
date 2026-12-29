import type { Metadata } from "next";
import Link from "next/link";
import { CodeBlock, DocsLayout } from "../ui";
import { FieldTable } from "../FieldTable";
import { DocsNav } from "../DocsNav";
import {
  localSections,
  localActions,
  localControls,
  localRefresh,
  localFileEndpoints,
  localCacheActions,
  localMediaFields,
  localDeviceFields,
  localExamples,
} from "../local-api";

export const metadata: Metadata = {
  title: "本地 API",
  description:
    "影視TV 本地 HTTP API：播放控制、裝置資訊、檔案管理、快取與同步的參數及範例。",
};

function ReferenceTable({
  label,
  columns,
  rows,
}: {
  label: string;
  columns: readonly string[];
  rows: readonly (readonly string[])[];
}) {
  return (
    <div className="table-scroll">
      <table className="method-table" aria-label={label}>
        <thead>
          <tr>
            {columns.map((column) => (
              <th scope="col" key={column}>
                {column}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row[0]}>
              {row.map((value, index) => (
                <td key={columns[index]} data-label={columns[index]}>
                  {index === 0 ? <code>{value}</code> : value}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default function LocalPage() {
  return (
    <DocsLayout
      title="本地 HTTP API"
      lead="透過 App 的區域網路服務，控制播放、管理檔案與同步資料。"
    >
      <div className="docs-layout wrap">
        <DocsNav items={localSections} />
        <div className="docs-content">
          <section id="connection">
            <h2>先確認連線位址</h2>
            <p>
              啟動 App，使用畫面顯示的服務位址。埠號從 <code>9978</code> 到 <code>9998</code>，
              取第一個可用的埠。
            </p>
            <div className="callout">
              <b>從其他裝置連線</b>
              <span>
                <code>127.0.0.1</code> 指目前裝置。從電腦或另一台手機操作時，
                請換成 App 裝置的區域網路 IP 與埠號。範例網址與 IP 僅供示意。
              </span>
            </div>
            <CodeBlock label="HTTP" path="連線測試（GET）">
              {`curl "http://127.0.0.1:9978/device"`}
            </CodeBlock>
            <p>
              方法約束：<code>/action</code>、<code>/newFolder</code>、<code>/delFolder</code>、
              <code>/delFile</code>、<code>/upload</code> 與 <code>/cache</code> 寫操作
              <b>僅支援 POST 表單</b>（不支援 GET 寫入）；只有 <code>/file</code> 唯讀瀏覽/下載
              與 <code>/cache?do=get</code> 讀操作支援 GET。表單格式為{' '}
              <code>application/x-www-form-urlencoded</code>（上傳為 multipart），
              中文、URL 與 JSON 字串以 <code>--data-urlencode</code> 編碼。
              Android 的 <code>/action</code> 會合併 URL Query 與 POST 表單參數，但官方範例一律把參數放在表單中。
            </p>
            <p>
              <code>/action</code>、<code>/device</code>、<code>/media</code> 均回傳{' '}
              <code>application/json</code>；<code>/file</code> 目錄列表回傳 JSON 字串。其他回應請依實際
              Content-Type 處理。
            </p>
            <div className="callout">
              <b>同源 Origin 與 CSRF 校驗（重要）</b>
              <span>
                Android 寫接口（<code>/action</code>、<code>/upload</code>、<code>/newFolder</code>、
                <code>/delFolder</code>、<code>/delFile</code>、<code>/cache</code> 的 set/del）要求 POST，
                並且 Origin（若存在）必須與請求 Host 同源；Origin 為 <code>&quot;null&quot;</code> 或跨來源回{' '}
                <b>403</b>。沒有 Origin 時檢查 Referer 同源；Origin 與 Referer 都沒有的本機/腳本 POST 相容放行。
                PC 端非本機回環呼叫寫接口需帶同源 Origin（區網腳本請加{' '}
                <code>-H &quot;Origin: http://&lt;裝置IP&gt;:&lt;埠&gt;&quot;</code>），跨來源瀏覽器 POST 一律拒絕。
              </span>
            </div>
            <div className="callout">
              <b>/action 回執與錯誤碼（不再收到即 200）</b>
              <span>
                成功統一回 HTTP 200 與 <code>{'{"code":0,"msg":"ok"}'}</code>；缺少必要參數、參數非法、檔案類型不支援或未知{' '}
                <code>do</code> 回 HTTP 400 與 <code>{'{"code":400,"msg":"具體原因"}'}</code>；無活躍播放或字幕未掛載回
                400/409；主執行緒處理超時回 503；跨來源或非 POST 回 403。請同時檢查 HTTP 狀態碼與{' '}
                <code>code == 0</code>（舊腳本相容：純文字 <code>OK</code> 也代表成功），非 0 code 應直接顯示回傳的{' '}
                <code>msg</code>。端點沒有通用 token 驗證，僅限可信任的區域網路使用。
              </span>
            </div>
          </section>

          <section id="action">
            <h2>/action：動作指令（僅 POST 表單）</h2>
            <p>
              僅支援 <b>POST 表單</b>，以必填的 <code>do</code> 選擇操作；GET 或空 <code>do</code> 會被拒絕。
            </p>
            <ReferenceTable
              label="動作參數"
              columns={["do", "參數", "用途"]}
              rows={localActions}
            />
            <h3>播放控制與即時彈幕</h3>
            <ReferenceTable
              label="播放控制指令"
              columns={["type", "用途"]}
              rows={localControls}
            />
            <CodeBlock label="HTTP" path="播放控制與彈幕（POST）">
              {`curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=control" --data-urlencode "type=pause"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=control" --data-urlencode "type=seek" --data-urlencode "position=120000"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=control" --data-urlencode "type=speed" --data-urlencode "speed=1.25"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=danmaku" --data-urlencode "text=範例彈幕"`}
            </CodeBlock>
            <p>
              <code>seek</code> 的 <code>position</code> 必須是非負整數毫秒；<code>speed</code> 的{' '}
              <code>speed</code> 必須在 0.1–5.0 之間。沒有活躍播放時回 409。遠端彈幕若未開啟彈幕開關或無播放中的彈幕視圖，
              會明確回 409 原因而不假裝已送出（彈幕開關預設關閉，不會因推送而自動打開）。
            </p>
            <h3>重新整理與推送資料</h3>
            <ReferenceTable
              label="刷新類型"
              columns={["type", "額外參數", "用途"]}
              rows={localRefresh}
            />
            <CodeBlock label="HTTP" path="刷新範例（POST）">
              {`curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=refresh" --data-urlencode "type=category"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=refresh" --data-urlencode "type=subtitle" --data-urlencode "path=https://example.com/subtitle.srt"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=refresh" --data-urlencode "type=vod" --data-urlencode 'json={"vod_id":"demo-1","vod_name":"範例項目"}'`}
            </CodeBlock>
            <h3>播放、搜尋、配置與檔案</h3>
            <CodeBlock label="HTTP" path="推送與設定（POST）">
              {`curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=push" --data-urlencode "url=https://example.com/video.m3u8"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=search" --data-urlencode "word=範例"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=setting" --data-urlencode "text=https://example.com/vod.json" --data-urlencode "name=示意配置"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=file" --data-urlencode "path=/TV/movie.mp4"

curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=file" --data-urlencode "path=/TV/subtitle.srt"`}
            </CodeBlock>
            <p>
              <code>do=file</code> 依副檔名分流（不分大小寫），<code>path</code> 必須位於共用儲存根目錄內
              （接受 <code>/TV/a.mp4</code>、<code>file:/TV/a.mp4</code> 或 <code>file:///...</code>）：
              <code>.apk</code> 交系統安裝器；<code>.srt</code>、<code>.ssa</code>、<code>.ass</code>{' '}
              掛載到目前活躍播放會話的字幕（未播放或宿主未就緒回 400/409）；常見影音副檔名
              （mp4/mkv/avi/mov/flv/webm/ts/mp3/flac/wav 等）直接起播本地檔（回 200 表示已受理起播）。
              其它副檔名（例如 <code>.json</code>、<code>.txt</code>）直接回 HTTP 400，絕不再寫入接口設定草稿。
            </p>
            <h3>投放既有觀看紀錄</h3>
            <p>
              <code>config</code> 使用 App 儲存的 Config 記錄，<code>device</code> 取自目標裝置的{' '}
              <code>/device</code>，<code>history</code> 沿用既有 History 記錄。
              請將範例替換為實際資料，config 不可改填整份站點配置。
            </p>
            <CodeBlock label="HTTP" path="投放表單（POST）">
              {`curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=cast" --data-urlencode 'config={"type":0,"url":"https://example.com/vod.json","name":"示意配置"}' --data-urlencode 'device={"uuid":"demo-android-id","name":"示意電視","ip":"http://192.0.2.10:9978","type":0}' --data-urlencode 'history={"key":"demo@@@demo-1@@@7","vodName":"範例項目","vodFlag":"Demo","vodRemarks":"第 1 集","episodeUrl":"demo://episode/1","position":120000}'`}
            </CodeBlock>
          </section>

          <section id="sync">
            <h2>/action（do=sync）：裝置同步（僅 POST 表單）</h2>
            <p>
              以 POST 表單傳送 JSON 字串（<code>do=sync</code> 也放在表單中）。mode 的方向以收到請求的 App 為準；
              回 <code>code:0</code> 表示請求已受理，不代表非同步載入配置或對端網路合併已全部完成。
            </p>
            <ReferenceTable
              label="同步參數"
              columns={["參數", "用途"]}
              rows={[
                ["type", "history＝觀看紀錄；keep＝收藏（必填）。"],
                ["mode", "0＝傳送並接收（預設）；1＝只接收；2＝只傳送。"],
                [
                  "device",
                  "mode 0 / 2 傳送時使用的目標 Device 物件字串；mode 為 0 或 2 時必填（非空）。",
                ],
                ["force", "字串 true 才啟用先刪後合併；未填或其他值不先刪除。"],
                [
                  "config",
                  "history 使用的 Config 物件字串；接收時必填，需要有效 url。",
                ],
                [
                  "targets",
                  "History[] 或 Keep[] 的 JSON 字串；mode 0 / 1 接收時必填。",
                ],
                [
                  "configs",
                  "keep 使用的 Config[] 物件陣列字串，不是 URL 字串陣列；keep 且 mode 0 / 1 時必填。",
                ],
              ]}
            />
            <div className="callout">
              <b>force=true 會刪除既有資料</b>
              <span>
                history 刪除對應配置的觀看紀錄；keep 刪除全部收藏。
                一般同步請省略 force 或填 false。
              </span>
            </div>
            <h3>收藏同步的資料關係</h3>
            <CodeBlock label="JSON / Sync" path="兩個表單欄位的解碼內容">
              {JSON.stringify(localExamples.sync, null, 2)}
            </CodeBlock>
            <p>
              將 <code>configs</code> 與 <code>targets</code> 分別轉為 JSON 表單字串。
              每筆 Keep.cid 須對應所屬的 Config.id，合併時會轉為本機配置 ID。
            </p>
            <CodeBlock label="HTTP" path="只接收收藏，不先刪除（POST）">
              {`curl -X POST "http://127.0.0.1:9978/action" --data-urlencode "do=sync" --data-urlencode "type=keep" --data-urlencode "mode=1" --data-urlencode "force=false" --data-urlencode 'configs=${JSON.stringify(localExamples.sync.configs)}' --data-urlencode 'targets=${JSON.stringify(localExamples.sync.targets)}'`}
            </CodeBlock>
            <p>
              觀看紀錄使用 <code>type=history</code>、單一 <code>config</code>{' '}
              與 History 陣列；合併會比較同名項目的 createTime。同步可能載入另一份配置，請先備份個人資料。
            </p>
          </section>

          <section id="remote">
            <h2>內建網頁分頁與播放控制</h2>
            <p>
              在瀏覽器開啟 App 的服務根網址 <code>/</code>，會載入內建 <code>index.html</code> 控制頁，共 6 個底部頁籤：
              搜尋、推送、彈幕、設定、本地（檔案）與播放控制。
            </p>
            <h3 id="navigation">分頁網址（?tab=）</h3>
            <p>
              <code>tab</code> 同時支援數字 <code>1</code>–<code>6</code> 與語意名；未知語意名或超出範圍的數字回到搜尋頁。
              帶 <code>?target=</code> 時預設進設定頁（沿用接口推送邏輯）。檔案頁可另帶{' '}
              <code>path</code> 作為初始目錄，例如 <code>/?tab=files&amp;path=/TV</code>。
            </p>
            <ReferenceTable
              label="網頁分頁網址"
              columns={["網址（語意名 / 數字）", "用途"]}
              rows={[
                ["/?tab=search 或 /?tab=1", "搜尋；未指定 tab 時的預設頁。"],
                ["/?tab=push 或 /?tab=2", "網址推送。"],
                ["/?tab=danmaku 或 /?tab=3", "即時彈幕。"],
                ["/?tab=settings 或 /?tab=4", "接口與 AI 翻譯設定（LITE 自動隱藏 AI 區）。"],
                ["/?tab=files 或 /?tab=5", "裝置檔案瀏覽、上傳、新建與刪除；支援 ?path=/TV。"],
                ["/?tab=remote、/?tab=control 或 /?tab=6", "播放控制（遙控）面板。"],
              ]}
            />
            <h3>播放控制頁與設定頁行為</h3>
            <p>
              第 6 頁「播放控制」提供播放/暫停、上一集、下一集、停止、進度滑桿與倍速選擇（0.75×、1×、1.25×、1.5×、2×）。
              拖動進度滑桿時只更新畫面時間文字，鬆手（change 事件）才送出 <code>type=seek</code>；只在播放控制頁顯示時每約 1.8
              秒輪詢一次 <code>GET /media</code>，切走即停止輪詢。當 <code>/media</code> 的 <code>active=false</code> 時，
              控制按鈕全部停用並顯示「當前未在播放」。
            </p>
            <p>
              LITE 裝置上，網頁啟動時讀取 <code>/device</code>，當 <code>platform === &quot;lite&quot;</code> 或{' '}
              <code>capabilities.aiSubtitle === false</code> 時隱藏 MTran/大模型設定區並顯示「當前設備版本不支持 AI 翻译配置」；
              讀取失敗時預設保留顯示，不影響 TV/Mobile/PC。
            </p>
            <div className="callout">
              <b>舊獨立遙控頁與 /remote* 端點：當前版本未實作</b>
              <span>
                <code>/remote.html</code>、<code>/remote</code>、<code>/remote/key</code>、
                <code>/remote/subtitle</code>、<code>/remote/danmaku</code>、<code>/remote/info</code> 與{' '}
                <code>/remote/artwork</code> 在當前 Android 版本均未實作，請勿呼叫。
                遙控請改用內建第 6 頁，或直接搭配 <code>POST /action</code>（<code>do=control</code>）與{' '}
                <code>GET /media</code>；字幕上傳後請用 <code>do=file</code> 掛載本機字幕。
              </span>
            </div>
          </section>

          <section id="logs">
            <h2>日誌下載與分享（當前版本未實作）</h2>
            <p>
              <b>以下端點在當前版本未實作，請勿依賴：</b><code>/logs.html</code>、<code>/log/info</code> 及相關日誌收集/分享介面均不存在。
              本頁不再提供這些路徑的 curl 範例；App 內建診斷匯出請使用 App 設定中的原生入口。
            </p>
          </section>

          <section id="media">
            <h2>/media：播放狀態（GET）</h2>
            <CodeBlock label="HTTP" path="查詢播放狀態">
              {`curl "http://127.0.0.1:9978/media"`}
            </CodeBlock>
            <p>
              回傳 <code>application/json</code>。有可用播放器時回傳 <code>code: 0</code>、<code>active</code>{' '}
              與下列狀態欄位；沒有播放服務、播放器已釋放或讀取超時時回傳{' '}
              <code>{'{"code":0,"active":false,...}'}</code> 的完整預設結構（<code>state:1</code>、數值 0、空字串欄位），
              不再回空物件 <code>{"{}"}</code>。原有 <code>state/speed/duration/position/url/title/artist/artwork</code>{' '}
              欄位全部保留，方便舊客戶端與遙控面板共用。
            </p>
            <CodeBlock label="JSON / Media" path="/media 回應">
              {JSON.stringify(localExamples.media, null, 2)}
            </CodeBlock>
            <FieldTable label="Media" fields={localMediaFields} />
          </section>

          <section id="device">
            <h2>/device：裝置資訊（GET）</h2>
            <p>
              Content-Type 為 <code>application/json</code>。保留原 <code>Device</code> 物件的全部欄位
              （<code>uuid</code>、<code>name</code>、<code>ip</code>、<code>type</code>、<code>serial</code>、
              <code>eth</code>、<code>wlan</code>、<code>time</code>，未儲存時無 <code>id</code>），
              因此仍可原樣交給 <code>Device.objectFrom</code> 或 <code>do=cast</code> / <code>do=sync</code> 的{' '}
              <code>device</code> 參數使用；同時新增 <code>platform</code>、<code>version</code> 與{' '}
              <code>capabilities</code>。其中 <code>ip</code> 是本機 HTTP 根位址（含 <code>http://</code>、區網 IP 與實際埠號）。
            </p>
            <CodeBlock label="JSON / Device" path="/device 回應">
              {JSON.stringify(localExamples.device, null, 2)}
            </CodeBlock>
            <FieldTable label="Device" fields={localDeviceFields} />
          </section>

          <section id="files">
            <h2>檔案與目錄管理</h2>
            <p>
              所有路徑以 Android 共用外部儲存根目錄 <code>Path.root()</code> 為準，並限制在該目錄內；
              本機 loopback 請求同樣不能越出共用根（不再享有 <code>Path.local</code> 私有目錄特權）。
              只有 <code>/file</code> 支援 GET 唯讀瀏覽；<code>/upload</code>、<code>/newFolder</code>、
              <code>/delFolder</code>、<code>/delFile</code> 僅支援 POST 並檢查同源 Origin（失敗回 403）。
            </p>
            <ReferenceTable
              label="檔案端點"
              columns={["端點", "使用方式", "參數與行為"]}
              rows={localFileEndpoints}
            />
            <CodeBlock label="HTTP" path="列目錄（GET）與建立資料夾（POST）">
              {`curl "http://127.0.0.1:9978/file/TV"

curl -X POST "http://127.0.0.1:9978/newFolder" --data-urlencode "path=TV" --data-urlencode "name=demo-empty"`}
            </CodeBlock>
            <CodeBlock label="JSON / Folder" path="瀏覽 /file/TV 的示意回應">
              {JSON.stringify(localExamples.folder, null, 2)}
            </CodeBlock>
            <ReferenceTable
              label="目錄回應欄位"
              columns={["欄位", "用途"]}
              rows={[
                [
                  "parent",
                  "位於根目錄時為 .；上一層是根目錄時為空字串；其他回傳上一層相對路徑。",
                ],
                ["files[].name", "檔案或目錄名稱。"],
                [
                  "files[].path",
                  "根目錄內的路徑通常帶前導 /，例如 /TV/demo.mp4。",
                ],
                [
                  "files[].time",
                  "最後修改時間，以裝置時區格式化為 yyyy/MM/dd HH:mm:ss。",
                ],
                ["files[].dir", "1＝目錄；0＝一般檔案。"],
              ]}
            />
            <h3>下載、Range 與快取</h3>
            <p>
              一般下載回傳 200；單一有效 Range 回傳 206；多段或無效範圍回傳 416；If-None-Match 命中 ETag 時回傳 304。
            </p>
            <CodeBlock label="HTTP" path="讀取前 1 KiB（GET）">
              {`curl "http://127.0.0.1:9978/file/TV/demo.mp4" -H "Range: bytes=0-1023" --output demo-part.bin`}
            </CodeBlock>
            <p>
              <code>/rename</code> 與 <code>/move</code> 在當前 Android 版本<b>未實作</b>，本文件不再提供對應範例。
            </p>
            <h3>一般上傳與刪除（僅 POST）</h3>
            <CodeBlock label="HTTP" path="上傳至已存在的 TV 目錄（POST multipart）">
              {`curl -X POST "http://127.0.0.1:9978/upload?path=TV" -F "file=@./subtitle.srt"`}
            </CodeBlock>
            <p>
              檔名取自 multipart 檔案欄位的 filename，不能是空字串、<code>.</code>、<code>..</code> 或包含路徑分隔符。
              ZIP 會解壓到指定目錄（有條目數與解壓大小上限保護），其他檔案使用原子複製；缺少檔案、目錄不存在或操作失敗會回傳
              500 錯誤訊息，Origin/方法不符回 403。內建網頁上傳使用 multipart 欄位名 <code>files-0</code> 等並帶{' '}
              <code>path</code> 表單欄位。
            </p>
            <div className="callout">
              <b>刪除端點會直接刪除資料</b>
              <span>
                /delFile 與 /delFolder 目前使用同一段遞迴刪除程式；不要依端點名稱假設目錄不會被刪除。
                下例只針對先前建立的示意目錄，執行前務必確認內容。
              </span>
            </div>
            <CodeBlock label="HTTP" path="刪除示意目錄（POST）">
              {`curl -X POST "http://127.0.0.1:9978/delFolder" --data-urlencode "path=TV/demo-empty"`}
            </CodeBlock>
            <p>
              上傳、新建與刪除都限制在共用儲存根目錄內，禁止刪除根目錄本身；路徑穿越會回 403/500 拒絕而不執行越界寫入。
            </p>
          </section>

          <section id="transfers">
            <h2>可續傳上傳與裝置下載（當前版本未實作）</h2>
            <p>
              <b>分塊/可續傳上傳與裝置下載任務在當前版本均未實作，已從可用 API 清單下線標示：</b>
              <code>/upload/start</code>、<code>/upload/chunk</code>、<code>/upload/finish</code> 以及{' '}
              <code>/download/start</code>、<code>/download/status</code>、<code>/download/pause</code>、
              <code>/download/resume</code>、<code>/download/cancel</code> 請勿呼叫。一般小檔上傳請改用上方{' '}
              <code>POST /upload</code>。
            </p>
          </section>

          <section id="cache">
            <h2>/cache：鍵值快取</h2>
            <p>
              <code>do=get</code> 支援 <b>GET</b>（或 HEAD）；<code>do=set</code> 與 <code>do=del</code>{' '}
              為寫操作，<b>僅支援 POST 表單</b>且須通過同源 Origin 檢查（失敗回 403），GET 呼叫不再允許寫入快取。
              路由只精確匹配 <code>/cache</code>。實際儲存鍵為{' '}
              <code>{'"cache_" + (rule 為空 ? "" : rule + "_") + key'}</code>；rule 可用來隔離不同爬蟲的名稱空間。
            </p>
            <ReferenceTable
              label="快取操作"
              columns={["do", "參數", "回應"]}
              rows={localCacheActions}
            />
            <CodeBlock label="HTTP" path="寫入（POST）、讀取（GET）與移除（POST）">
              {`curl -X POST "http://127.0.0.1:9978/cache" --data-urlencode "do=set" --data-urlencode "rule=demo" --data-urlencode "key=greeting" --data-urlencode "value=Hello"

curl "http://127.0.0.1:9978/cache?do=get&rule=demo&key=greeting"

curl -X POST "http://127.0.0.1:9978/cache" --data-urlencode "do=del" --data-urlencode "rule=demo" --data-urlencode "key=greeting"`}
            </CodeBlock>
          </section>

          <section id="internal">
            <h2>代理與 App 內部端點</h2>
            <ReferenceTable
              label="內部端點"
              columns={["端點", "參數與行為"]}
              rows={[
                [
                  "/proxy",
                  "把 Query / 表單參數、請求標頭、parseBody 產生的 files 依序合併後交給 BaseLoader.proxy；後加入的同名鍵會覆蓋前者。",
                ],
                [
                  "/parse（僅 Android）",
                  "jxs 為以分號分隔的解析前綴；url 為目標網址。parse.html 會以每個前綴 + url 建立 iframe，回傳 text/html。",
                ],
                [
                  "/image/{key}",
                  "讀取 ImgUtil 已快取的圖片資料，使用圖片本身的 MIME；找不到 key 時回傳 404。不是任意網址的圖片下載 API。",
                ],
                [
                  "/tvbus（僅 Android）",
                  "回傳目前直播配置 Core 的 RESP 字串，不是頻道列表。",
                ],
                [
                  "/",
                  "回傳 App 內建的 index.html 控制頁；其他未匹配路徑會嘗試讀取內建資源，不存在則回傳 404。",
                ],
              ]}
            />
            <p>
              /proxy 的 POST body 不是一律直接攤平成參數：一般表單進入 parms，multipart 會提供暫存檔資訊，
              原始 body 依 NanoHTTPD 的 parseBody 結果傳遞。爬蟲回應決定狀態、Content-Type、串流與標頭；
              無效回應或例外會回傳 500。
            </p>
            <CodeBlock label="HTTP" path="解析頁範例（GET 唯讀渲染頁面）">
              {`curl "http://127.0.0.1:9978/parse?jxs=https%3A%2F%2Fexample.com%2Fparse%3Furl%3D&url=https%3A%2F%2Fexample.com%2Fwatch%2Fdemo-1"`}
            </CodeBlock>
            <p>
              代理回傳格式與各語言差異請見{' '}
              <Link className="inline-link" href="/spider#proxy">
                Spider Proxy 回傳
              </Link>
              ；RESP 欄位請見{' '}
              <Link className="inline-link" href="/config#core">
                Core 配置
              </Link>
              。
            </p>
          </section>
        </div>
      </div>
    </DocsLayout>
  );
}
