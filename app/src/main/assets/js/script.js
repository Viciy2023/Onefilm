var icDir = "data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='%23F5A623'><path d='M10 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z'/></svg>";
var icFile = "data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='%23717970'><path d='M14 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8l-6-6zm4 18H6V4h7v5h5v11z'/></svg>";
var currentRoot = '';
var currentFile = '';
var currentParent = '';
var longPressTimer = null;
var longPressTriggered = false;
var pendingDelFolder = null;
var warnToastTimer = null;
var danmakuMode = 1;
var danmakuSize = 25;
var dialogClosing = false;
var activePanel = 1;
var pushTarget = '';
var initialFilePath = '';
var controlPollTimer = null;
var controlSeekDraggingUntil = 0;
var currentMediaState = null;

var TAB_ALIAS = {
    search: 1,
    push: 2,
    danmaku: 3,
    settings: 4,
    files: 5,
    remote: 6,
    control: 6,
    play: 6
};

function trimStr(s) {
    return String(s == null ? '' : s).replace(/^\s+|\s+$/g, '');
}

/** 手写 query 解析（不依赖旧版 Chromium 缺失的现代查询串对象）。 */
function parseQuery(search) {
    var out = {};
    var raw = String(search || '').replace(/^\?/, '');
    if (!raw) return out;
    var parts = raw.split('&');
    for (var i = 0; i < parts.length; i++) {
        if (!parts[i]) continue;
        var eq = parts[i].indexOf('=');
        var key = eq >= 0 ? parts[i].substring(0, eq) : parts[i];
        var val = eq >= 0 ? parts[i].substring(eq + 1) : '';
        try {
            key = decodeURIComponent(key.replace(/\+/g, ' '));
            val = decodeURIComponent(val.replace(/\+/g, ' '));
        } catch (ignore) {}
        out[key] = val;
    }
    return out;
}

function resolveTab(rawTab) {
    var key = trimStr(rawTab).toLowerCase();
    if (/^\d+$/.test(key)) {
        var num = parseInt(key, 10);
        return (num >= 1 && num <= 6) ? num : 1;
    }
    return TAB_ALIAS[key] || 1;
}

function normalizeListPath(p) {
    var path = trimStr(p);
    if (path && path.charAt(0) !== '/') path = '/' + path;
    return path;
}

function toFileUri(path) {
    var p = String(path || '');
    if (/^file:/i.test(p)) return p;
    if (p.charAt(0) === '/') return 'file://' + p;
    return 'file:///' + p;
}

function isEnterKey(e) {
    return e && (e.key === 'Enter' || e.keyCode === 13 || e.which === 13);
}

function search() {
    doAction('search', { word: $('#keyword').val() });
}

function push() {
    doAction('push', { url: $('#push_url').val() });
}

/**
 * /action 响应判定：code == 0 或纯文本 OK 视为成功；非 0 code / 非法响应给出真实 msg。
 * 兼容 PC 端 {"code":0} 与旧版纯文本 OK。
 */
function interpretActionResponse(text) {
    var body = trimStr(text);
    if (body === 'OK') return { ok: true, msg: 'ok' };
    if (!body) return { ok: false, msg: t('err.badResponse') };
    var obj = null;
    try {
        obj = JSON.parse(body);
    } catch (ignore) {
        obj = null;
    }
    if (obj && typeof obj === 'object') {
        if (obj.code !== undefined && obj.code !== null) {
            var code = Number(obj.code);
            if (!isNaN(code) && code === 0) return { ok: true, msg: obj.msg ? String(obj.msg) : 'ok' };
            return { ok: false, msg: obj.msg ? String(obj.msg) : (t('push.fail') + ' (' + String(obj.code) + ')') };
        }
        return { ok: false, msg: obj.msg ? String(obj.msg) : t('err.badResponse') };
    }
    return { ok: false, msg: body };
}

function extractErrorMessage(xhr) {
    var text = xhr && xhr.responseText ? String(xhr.responseText) : '';
    var body = trimStr(text);
    if (body) {
        try {
            var obj = JSON.parse(body);
            if (obj && obj.msg) return String(obj.msg);
        } catch (ignore) {}
        return body;
    }
    if (xhr && xhr.status) return 'HTTP ' + xhr.status;
    return t('push.fail');
}

/** 统一 POST /action 的 Deferred Promise，只有 code==0 或文本 OK 才 resolve。 */
function postAction(params) {
    var deferred = $.Deferred();
    $.ajax({ url: '/action', type: 'POST', data: params, dataType: 'text', cache: false })
        .done(function (text) {
            var result = interpretActionResponse(text);
            if (result.ok) deferred.resolve(result);
            else deferred.reject({ message: result.msg });
        })
        .fail(function (xhr) {
            deferred.reject({ message: extractErrorMessage(xhr) });
        });
    return deferred.promise();
}

function sendSettingPayload(payload, finishOne) {
    postAction(payload)
        .done(function () { finishOne(null); })
        .fail(function (err) { finishOne(err && err.message ? err.message : t('push.fail')); });
}

// 接口推送：一次可推多个字段，全部结束后汇总真实回执，不把 HTTP 200 的 error code 当成功
function pushSettings(pairs, target) {
    if (!pairs || pairs.length === 0) return;
    var remaining = pairs.length;
    var errors = [];
    function finishOne(errMsg) {
        if (errMsg) errors.push(errMsg);
        remaining--;
        if (remaining === 0) {
            if (errors.length === 0) warnToast(t('push.ok'));
            else warnToast(errors.length === 1 ? errors[0] : t('push.fail') + ': ' + errors.join('；'));
        }
    }
    for (var i = 0; i < pairs.length; i++) {
        var payload = { do: 'setting', name: pairs[i][0], text: pairs[i][1] };
        if (target) payload.target = target;
        sendSettingPayload(payload, finishOne);
    }
}

function setting() {
    pushSettings([[$('#setting_name').val(), $('#setting_text').val()]], pushTarget);
}

// AI 字幕翻译：MTranServer / 大模型。服务端按 name 分发，LITE 会明确返回 400 原因。
function pushAiMtran() {
    pushSettings([
        ['mtran_url', $('#ai_mtran_url').val()],
        ['mtran_key', $('#ai_mtran_key').val()]
    ]);
}

function pushAiLlm() {
    pushSettings([
        ['llm_url', $('#ai_llm_url').val()],
        ['llm_key', $('#ai_llm_key').val()],
        ['llm_model', $('#ai_llm_model').val()]
    ]);
}

function sendDanmaku() {
    var text = trimStr($('#danmaku_text').val());
    if (!text) return;
    doAction('danmaku', { text: '[0.0,' + danmakuMode + ',' + danmakuSize + ',16777215]' + text }, function (ok) {
        // 仅在服务端确认弹幕已投递时才清空输入框，失败保留原文便于重发
        if (ok) $('#danmaku_text').val('');
    });
}

function showDanmakuModeDialog() {
    $('#danmakuModeDialog .md-dialog-list-item').removeClass('active');
    $('#danmakuModeDialog .md-dialog-list-item[data-val="' + danmakuMode + '"]').addClass('active');
    openDialog('danmakuModeDialog');
}

function setDanmakuMode(val, key) {
    danmakuMode = val;
    $('#danmaku_mode_label').text(t('danmaku.mode.' + key));
    closeDialog('danmakuModeDialog');
}

function showDanmakuSizeDialog() {
    $('#danmakuSizeDialog .md-dialog-list-item').removeClass('active');
    $('#danmakuSizeDialog .md-dialog-list-item[data-val="' + danmakuSize + '"]').addClass('active');
    openDialog('danmakuSizeDialog');
}

function setDanmakuSize(val, key) {
    danmakuSize = val;
    $('#danmaku_size_label').text(t('danmaku.size.' + key));
    closeDialog('danmakuSizeDialog');
}

function doAction(action, kv, doneCallback, silentSuccess) {
    var tips = {
        search: t('action.searchOk'),
        push: t('action.pushOk'),
        danmaku: t('action.danmakuOk')
    };
    var payload = { do: action };
    if (kv) {
        for (var k in kv) {
            if (Object.prototype.hasOwnProperty.call(kv, k)) payload[k] = kv[k];
        }
    }
    postAction(payload)
        .done(function () {
            if (!silentSuccess) warnToast(tips[action] || t('push.ok'));
            if (doneCallback) doneCallback(true);
        })
        .fail(function (err) {
            warnToast(err && err.message ? err.message : t('push.fail'));
            if (doneCallback) doneCallback(false);
        });
}

function openDialog(id) {
    $('#' + id).show();
    history.pushState({ dialog: id }, '');
}

function closeDialog(id) {
    dialogClosing = true;
    $('#' + id).hide();
    history.back();
}

function startLongPress(callback) {
    longPressTriggered = false;
    cancelLongPress();
    longPressTimer = setTimeout(function () {
        longPressTriggered = true;
        longPressTimer = null;
        callback();
    }, 500);
}

function cancelLongPress() {
    if (longPressTimer) {
        clearTimeout(longPressTimer);
        longPressTimer = null;
    }
}

function escHtml(s) {
    return String(s == null ? '' : s)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function buildParentItem() {
    return '<a class="file-item file-parent" href="javascript:void(0)">' +
        '<img class="file-icon" src="' + icDir + '" alt="">' +
        '<div class="file-info"><div class="file-name">..</div></div></a>';
}

function buildDirItem(name, time, path) {
    return '<a class="file-item file-dir" data-path="' + escHtml(path) + '" href="javascript:void(0)">' +
        '<img class="file-icon" src="' + icDir + '" alt="">' +
        '<div class="file-info"><div class="file-name">' + escHtml(name) + '</div><div class="file-time">' + escHtml(time) + '</div></div></a>';
}

function buildFileItem(name, time, path) {
    return '<a class="file-item file-node" data-path="' + escHtml(path) + '" href="javascript:void(0)">' +
        '<img class="file-icon" src="' + icFile + '" alt="">' +
        '<div class="file-info"><div class="file-name">' + escHtml(name) + '</div><div class="file-time">' + escHtml(time) + '</div></div></a>';
}

function addFile(node) {
    $('#file_list').append(node);
}

function selectFile(path) {
    currentFile = path;
    $('#fileUrl').text(toFileUri(path));
    openDialog('fileInfoDialog');
}

function pushFile(yes) {
    closeDialog('fileInfoDialog');
    if (yes === 1) doAction('file', { path: toFileUri(currentFile) });
}

function listFile(path, addHistory) {
    var targetPath = normalizeListPath(path);
    var addToHistory = !!addHistory;
    var loadingTimer = setTimeout(function () { $('#loadingToast').show(); }, 200);
    $.ajax({ url: '/file' + targetPath, type: 'GET', dataType: 'text', cache: false })
        .done(function (res) {
            clearTimeout(loadingTimer);
            var info = null;
            try {
                info = JSON.parse(res);
            } catch (e) {
                info = null;
            }
            if (!info || !$.isArray(info.files)) {
                $('#loadingToast').hide();
                warnToast(t('err.badResponse'));
                return;
            }
            var parent = info.parent;
            currentRoot = targetPath;
            currentParent = parent;
            var array = info.files;
            if (targetPath === '' && array.length === 0) warnToast(t('err.noStorage'));
            $('#file_list').html('');
            if (parent !== '.') addFile(buildParentItem());
            for (var i = 0; i < array.length; i++) {
                var node = array[i];
                if (node.dir === 1) addFile(buildDirItem(node.name, node.time, node.path));
                else addFile(buildFileItem(node.name, node.time, node.path));
            }
            if (addToHistory) history.pushState(targetPath, '');
            $('#loadingToast').hide();
        })
        .fail(function () {
            clearTimeout(loadingTimer);
            $('#loadingToast').hide();
            warnToast(t('err.loadFailed'));
        });
}

function uploadFile() {
    $('#file_uploader').click();
}

function onFileSelected() {
    var files = $('#file_uploader')[0].files;
    if (!files || files.length === 0) return;
    var names = [];
    for (var i = 0; i < files.length; i++) names.push(files[i].name);
    $('#uploadTipContent').text(names.join(', '));
    openDialog('uploadTip');
}

function confirmUpload(yes) {
    closeDialog('uploadTip');
    if (yes !== 1) return;
    var files = $('#file_uploader')[0].files;
    if (!files || files.length === 0) return;
    var formData = new FormData();
    formData.append('path', currentRoot);
    for (var i = 0; i < files.length; i++) formData.append('files-' + i, files[i]);
    $('#loadingToast').show();
    $.ajax({
        url: '/upload',
        type: 'post',
        data: formData,
        processData: false,
        contentType: false,
        success: function () {
            listFile(currentRoot);
        },
        error: function (xhr) {
            warnToast(extractErrorMessage(xhr));
        },
        complete: function () {
            $('#loadingToast').hide();
            $('#file_uploader').val('');
        }
    });
}

function showNewFolderDialog() {
    openDialog('newFolder');
}

function confirmNewFolder(yes) {
    closeDialog('newFolder');
    var name = trimStr($('#newFolderContent').val());
    $('#newFolderContent').val('');
    if (yes !== 1 || name.length === 0) return;
    $('#loadingToast').show();
    $.post('/newFolder', { path: currentRoot, name: name })
        .done(function () {
            $('#loadingToast').hide();
            listFile(currentRoot);
        })
        .fail(function (xhr) {
            $('#loadingToast').hide();
            warnToast(extractErrorMessage(xhr));
        });
}

function showDelFolderDialog(path, refreshPath) {
    pendingDelFolder = { path: path, refreshPath: refreshPath };
    $('#delFolderContent').text(t('file.confirmDelete') + path);
    openDialog('delFolder');
}

function confirmDelFolder(yes) {
    closeDialog('delFolder');
    if (yes !== 1 || !pendingDelFolder) {
        pendingDelFolder = null;
        return;
    }
    var path = pendingDelFolder.path;
    var refreshPath = pendingDelFolder.refreshPath;
    pendingDelFolder = null;
    $('#loadingToast').show();
    $.post('/delFolder', { path: path })
        .done(function () {
            $('#loadingToast').hide();
            listFile(refreshPath);
        })
        .fail(function (xhr) {
            $('#loadingToast').hide();
            warnToast(extractErrorMessage(xhr));
        });
}

function showDelFileDialog(path) {
    currentFile = path;
    $('#delFileContent').text(t('file.confirmDelete') + path);
    openDialog('delFile');
}

function confirmDelFile(yes) {
    closeDialog('delFile');
    if (yes !== 1) return;
    $('#loadingToast').show();
    $.post('/delFile', { path: currentFile })
        .done(function () {
            $('#loadingToast').hide();
            listFile(currentRoot);
        })
        .fail(function (xhr) {
            $('#loadingToast').hide();
            warnToast(extractErrorMessage(xhr));
        });
}

function warnToast(msg) {
    $('#warnToastContent').text(msg);
    $('#warnToast').show();
    if (warnToastTimer) clearTimeout(warnToastTimer);
    warnToastTimer = setTimeout(function () {
        $('#warnToast').hide();
        warnToastTimer = null;
    }, 2500);
}

function showPanel(id) {
    var count = 0;
    while (document.getElementById('panel' + (count + 1))) count++;
    id = Number(id);
    if (!(id >= 1 && id <= count)) id = 1;
    activePanel = id;
    for (var i = 1; i <= count; i++) {
        $('#panel' + i).toggleClass('active', i === id);
        $('#tab' + i).toggleClass('active', i === id);
    }
    if (id === 5 && document.getElementById('file_list').innerHTML === '') {
        listFile(initialFilePath, false);
    }
    if (id === 6) startControlPolling();
    else stopControlPolling();
}

// -------------------- 播放控制面板 --------------------

function formatClock(ms) {
    var sec = Math.floor(Math.max(0, Number(ms) || 0) / 1000);
    var s = sec % 60;
    var m = Math.floor(sec / 60) % 60;
    var h = Math.floor(sec / 3600);
    var sm = s < 10 ? '0' + s : '' + s;
    var hm = m < 10 ? '0' + m : '' + m;
    return h > 0 ? h + ':' + hm + ':' + sm : hm + ':' + sm;
}

function setControlEnabled(active, seekable) {
    var ids = ['controlPrevBtn', 'controlPlayPauseBtn', 'controlNextBtn', 'controlStopBtn', 'controlSpeed'];
    for (var i = 0; i < ids.length; i++) {
        var el = document.getElementById(ids[i]);
        if (el) el.disabled = !active;
    }
    var seek = document.getElementById('controlSeek');
    if (seek) seek.disabled = !(active && seekable);
}

function startControlPolling() {
    stopControlPolling();
    pollMedia();
    controlPollTimer = setInterval(function () {
        if (activePanel === 6) pollMedia();
    }, 1800);
}

function stopControlPolling() {
    if (controlPollTimer) {
        clearInterval(controlPollTimer);
        controlPollTimer = null;
    }
}

function pollMedia() {
    if (activePanel !== 6) return;
    $.ajax({ url: '/media', type: 'GET', dataType: 'json', cache: false, timeout: 4000 })
        .done(function (res) {
            if (activePanel === 6 && res) applyMediaState(res);
        })
        .fail(function () {
            if (activePanel !== 6) return;
            currentMediaState = null;
            setControlEnabled(false, false);
            $('#controlStatus').text(t('control.loadFailed'));
        });
}

function applyMediaState(res) {
    currentMediaState = res;
    var active = (typeof res.active === 'boolean') ? res.active : !!(res.url && Number(res.state) !== 1);
    var dur = Number(res.duration) || 0;
    if (dur < 0) dur = 0;
    var pos = Number(res.position) || 0;
    if (pos < 0) pos = 0;
    var speed = Number(res.speed) || 1;
    setControlEnabled(active, dur > 0);

    var titleEl = document.getElementById('controlTitle');
    if (!active) {
        if (titleEl) titleEl.textContent = '-';
        $('#controlStatus').text(t('control.idle'));
        $('#controlPlayPauseLabel').text(t('control.play'));
        $('#controlSeek').attr('max', 1000).val(0);
        $('#controlPositionText').text('00:00');
        $('#controlDurationText').text('00:00');
        return;
    }

    if (titleEl) titleEl.textContent = res.title || res.url || '';
    var state = Number(res.state);
    var stateKey = state === 3 ? 'control.state.playing'
        : (state === 6 ? 'control.state.buffering'
            : (state === 2 ? 'control.state.paused' : 'control.state.stopped'));
    $('#controlStatus').text(t(stateKey) + ' · ' + speed + 'x');
    $('#controlPlayPauseLabel').text(state === 3 ? t('control.pause') : t('control.play'));

    var seekEl = document.getElementById('controlSeek');
    if (seekEl && Date.now() > controlSeekDraggingUntil) {
        seekEl.max = dur > 0 ? String(dur) : '1000';
        seekEl.value = dur > 0 ? String(Math.min(Math.round(pos), Math.round(dur))) : '0';
    }
    $('#controlPositionText').text(formatClock(pos));
    $('#controlDurationText').text(dur > 0 ? formatClock(dur) : '--:--');

    var speedEl = document.getElementById('controlSpeed');
    if (speedEl && document.activeElement !== speedEl) {
        var matched = false;
        for (var i = 0; i < speedEl.options.length; i++) {
            if (Math.abs(Number(speedEl.options[i].value) - speed) < 0.01) {
                speedEl.selectedIndex = i;
                matched = true;
                break;
            }
        }
        if (!matched && speed > 0) {
            var opt = document.createElement('option');
            opt.value = String(speed);
            opt.text = speed + 'x';
            speedEl.appendChild(opt);
            speedEl.value = String(speed);
        }
    }
}

function sendControl(type, extra) {
    var kv = { type: type };
    if (extra) {
        for (var k in extra) {
            if (Object.prototype.hasOwnProperty.call(extra, k)) kv[k] = extra[k];
        }
    }
    doAction('control', kv, function (ok) {
        if (ok) {
            setTimeout(function () {
                if (activePanel === 6) pollMedia();
            }, 300);
        }
    }, true);
}

function toggleControlPlay() {
    var playing = currentMediaState && Number(currentMediaState.state) === 3;
    sendControl(playing ? 'pause' : 'play');
}

function onSeekInput() {
    // 拖动中只刷新本地时间文字并暂缓轮询覆盖，不发送 seek 请求
    controlSeekDraggingUntil = Date.now() + 2000;
    $('#controlPositionText').text(formatClock(Number($('#controlSeek').val())));
}

function onSeekCommit() {
    // 松手（change）才发送 seek
    controlSeekDraggingUntil = Date.now() + 800;
    var pos = Math.round(Number($('#controlSeek').val()) || 0);
    sendControl('seek', { position: String(pos < 0 ? 0 : pos) });
}

function onSpeedChange() {
    var speed = $('#controlSpeed').val();
    if (speed) sendControl('speed', { speed: speed });
}

function loadDeviceCapabilities() {
    // 读取失败默认保持 AI 区显示，绝不影响 TV/Mobile/PC 正常配置
    $.ajax({ url: '/device', type: 'GET', dataType: 'json', cache: false, timeout: 4000 })
        .done(function (info) {
            if (!info || typeof info !== 'object') return;
            var unsupported = info.platform === 'lite'
                || (info.capabilities && info.capabilities.aiSubtitle === false);
            if (unsupported) {
                $('#aiSection').css('display', 'none');
                $('#aiUnsupportedNote').show();
            } else {
                $('#aiSection').css('display', 'flex');
                $('#aiUnsupportedNote').hide();
            }
        });
}

$(function () {
    $('#keyword').on('keydown', function (e) { if (isEnterKey(e)) { this.blur(); search(); } });
    $('#push_url').on('keydown', function (e) { if (isEnterKey(e)) { this.blur(); push(); } });
    $('#danmaku_text').on('keydown', function (e) { if (isEnterKey(e)) { this.blur(); sendDanmaku(); } });
    $('#setting_name, #setting_text').on('keydown', function (e) { if (isEnterKey(e)) { this.blur(); setting(); } });
    $('#newFolderContent').on('keydown', function (e) { if (isEnterKey(e)) { this.blur(); confirmNewFolder(1); } });

    $('#file_list').on('click', '.file-parent', function () { history.back(); });
    $('#file_list').on('click', '.file-dir', function () {
        if (!longPressTriggered) listFile($(this).attr('data-path'), true);
    });
    $('#file_list').on('click', '.file-node', function () {
        if (!longPressTriggered) selectFile($(this).attr('data-path'));
    });
    $('#file_list').on('touchstart', '.file-dir, .file-node', function () {
        var $item = $(this);
        startLongPress(function () {
            if ($item.hasClass('file-dir')) showDelFolderDialog($item.attr('data-path'), currentRoot);
            else showDelFileDialog($item.attr('data-path'));
        });
    });
    $('#file_list').on('touchmove touchend touchcancel', '.file-dir, .file-node', function () {
        cancelLongPress();
    });
    $('#file_list').on('contextmenu', '.file-dir, .file-node', function (e) {
        e.preventDefault();
        var path = $(this).attr('data-path');
        if ($(this).hasClass('file-dir')) showDelFolderDialog(path, currentRoot);
        else showDelFileDialog(path);
        return false;
    });

    var pageParams = parseQuery(window.location.search);
    pushTarget = pageParams.target || '';
    var tab = pushTarget ? 4 : resolveTab(pageParams.tab);
    initialFilePath = normalizeListPath(pageParams.path || '');
    history.replaceState(null, document.title, window.location.href);
    showPanel(tab);
    loadDeviceCapabilities();
});

/* 一键导出并下载脱敏诊断包（纯 ES5） */
function downloadDiagnostics() {
    var xhr = new XMLHttpRequest();
    xhr.open('POST', '/diag/export', true);
    xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded; charset=UTF-8');
    xhr.onreadystatechange = function () {
        if (xhr.readyState !== 4) return;
        var ok = false;
        var url = '';
        var msg = t('diag.fail');
        try {
            var res = JSON.parse(xhr.responseText);
            if (res && res.code === 0 && res.url) {
                ok = true;
                url = res.url;
            } else if (res && res.msg) {
                msg = res.msg;
            }
        } catch (e) {}
        if (ok) {
            var a = document.createElement('a');
            a.href = url;
            a.style.display = 'none';
            document.body.appendChild(a);
            a.click();
            document.body.removeChild(a);
        } else if (window.alert) {
            alert(msg);
        }
    };
    try { xhr.send(''); } catch (err) { if (window.alert) alert(t('diag.fail')); }
}

/* 打开本机非敏感配置迁移包（纯 ES5） */
function openConfigBundle() {
    window.open('/config-bundle.json', '_blank');
}
