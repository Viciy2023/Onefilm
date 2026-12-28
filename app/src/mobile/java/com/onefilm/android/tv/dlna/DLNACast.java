package com.onefilm.android.tv.dlna;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.R;
import com.onefilm.android.tv.bean.CastVideo;
import com.onefilm.android.tv.bean.Device;
import com.onefilm.android.tv.utils.Notify;

import org.jupnp.controlpoint.ControlPoint;
import org.jupnp.model.action.ActionInvocation;
import org.jupnp.model.message.UpnpResponse;
import org.jupnp.model.meta.RemoteService;
import org.jupnp.support.avtransport.callback.Play;
import org.jupnp.support.avtransport.callback.Seek;
import org.jupnp.support.avtransport.callback.SetAVTransportURI;
import org.jupnp.support.contentdirectory.DIDLParser;
import org.jupnp.support.model.DIDLContent;
import org.jupnp.support.model.DIDLObject;
import org.jupnp.support.model.ProtocolInfo;
import org.jupnp.support.model.Res;
import org.jupnp.support.model.SeekMode;
import org.jupnp.support.model.item.VideoItem;

import java.util.Locale;

public record DLNACast(CastVideo video, Runnable runnable) {

    public void cast(Device item) {
        cast(item, null);
    }

    /** 带失败回调的投屏：Play 成功后才执行 runnable 成功回调，失败通知调用方 onFailure 以便本地继续播放。 */
    public void cast(Device item, java.util.function.Consumer<String> onFailure) {
        DLNACastManager mgr = DLNACastManager.get();
        ControlPoint control = mgr.getControlPoint();
        RemoteService service = mgr.findAVTransport(item);
        if (service != null && control != null) {
            control.execute(uriAction(control, service, onFailure));
        } else {
            App.post(() -> {
                Notify.show(R.string.device_offline);
                if (onFailure != null) onFailure.accept("device offline");
            });
        }
    }

    private String buildMetaData() {
        try {
            DIDLContent content = new DIDLContent();
            VideoItem item = new VideoItem("0", "-1", video.name(), "", new Res(new ProtocolInfo("http-get:*:video/*:*"), 0L, video.url()));
            if (!video.headers().isEmpty()) item.addProperty(new DIDLObject.Property.DC.DESCRIPTION(App.gson().toJson(video.headers())));
            content.addItem(item);
            return new DIDLParser().generate(content);
        } catch (Exception e) {
            return "";
        }
    }

    private SetAVTransportURI uriAction(ControlPoint control, RemoteService service, java.util.function.Consumer<String> onFailure) {
        return new SetAVTransportURI(service, video.url(), buildMetaData()) {
            @Override
            public void success(ActionInvocation i) {
                control.execute(playAction(control, service, onFailure));
            }

            @Override
            public void failure(ActionInvocation i, UpnpResponse r, String msg) {
                App.post(() -> {
                    Notify.show(msg);
                    if (onFailure != null) onFailure.accept(msg);
                });
            }
        };
    }

    private Play playAction(ControlPoint control, RemoteService service, java.util.function.Consumer<String> onFailure) {
        return new Play(service) {
            @Override
            public void success(ActionInvocation i) {
                if (video.position() > 0) {
                    control.execute(seekAction(service));
                    // 部分电视在 Play 回调时还没准备好 Seek，延迟再发一次。
                    App.post(() -> control.execute(seekAction(service)), 2000);
                }
                App.post(runnable);
            }

            @Override
            public void failure(ActionInvocation i, UpnpResponse r, String msg) {
                App.post(() -> {
                    Notify.show(msg);
                    if (onFailure != null) onFailure.accept(msg);
                });
            }
        };
    }

    private Seek seekAction(RemoteService service) {
        return new Seek(service, SeekMode.REL_TIME, formatMs(video.position())) {
            @Override
            public void success(ActionInvocation i) {
            }

            @Override
            public void failure(ActionInvocation i, UpnpResponse r, String m) {
            }
        };
    }

    private String formatMs(long ms) {
        if (ms <= 0) return "00:00:00";
        long s = ms / 1000;
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }
}
