package com.onefilm.android.tv.aisubtitle;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 支持的 ASR 语种与模型文件清单。
 *
 * <p>`dataset` 必须与 `tools/publish-ai-models.ps1` 上传到 R2 的目录名、以及 `ai-models.json`
 * 里的 `dataset` 字段完全一致；`files` 是模型目录下必须存在的文件。
 *
 * <p>模型类型只有两种，与上游 `AsrModel.Engine` 对齐：
 * <ul>
 *   <li>{@link Kind#ZIPFORMER_CTC}：单文件 `model.int8.onnx` + `tokens.txt`（普通话）；</li>
 *   <li>{@link Kind#TRANSDUCER}：`encoder.onnx` + `decoder.onnx` + `joiner.onnx` + `tokens.txt`。</li>
 * </ul>
 *
 * <p>离线模型（粤语/日语/韩语，需 VAD 切段）尚未接入，见 P6 后续。
 */
public enum AsrCatalog {

    // 标准模型（精度高，适合手机/性能好的盒子）
    ZH("zh", "普通话", "mandarin-zipformer-ctc", Kind.ZIPFORMER_CTC, "zipformer2_ctc", 16000, 150L * 1024 * 1024,
            "model.int8.onnx", "tokens.txt"),
    // 精简模型（体积小、算力需求低，适合 4 核电视；162MB 大模型在 Amlogic 上 RTF≈2.3 会严重滞后）
    ZH_SMALL("zh_small", "普通话（精简）", "mandarin-small-ctc", Kind.ZIPFORMER_CTC, "zipformer2_ctc", 16000, 20L * 1024 * 1024,
            "model.int8.onnx", "tokens.txt"),
    EN("en", "英语", "english-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 60L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    // 英语精简：20M zipformer（45MB），低端电视可用
    EN_SMALL("en_small", "英语（精简）", "english-small-20m", Kind.TRANSDUCER, "", 16000, 30L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    DE("de", "德语", "german-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 60L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    FR("fr", "法语", "french-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 60L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    ES("es", "西班牙语", "spanish-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    // 2024-06 版本是 zipformer v1：model_type 留空由 sherpa 自动识别（与官方示例一致）
    KO("ko", "韩语", "korean-zipformer-streaming", Kind.TRANSDUCER, "", 16000, 30L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    // 俄语：vosk zipformer（16kHz transducer）。原 T-one 是 8kHz，
    // 与 silero VAD 的 16kHz 硬校验冲突，sherpa-onnx 会直接 abort（直播里选俄语会闪退）。
    RU("ru", "俄语", "russian-vosk-zipformer-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 20L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    // 离线（VAD 切段 + OfflineRecognizer）：粤语 Wenet CTC
    YUE("yue", "粤语", "cantonese-wenetspeech-ctc", Kind.WENET_CTC, "wenet_ctc", 16000, 120L * 1024 * 1024,
            "model.int8.onnx", "tokens.txt"),
    // 离线：日语 Moonshine（.ort 量化模型）
    JA("ja", "日语", "japanese-moonshine-tiny", Kind.MOONSHINE, "moonshine", 16000, 10L * 1024 * 1024,
            "encoder_model.ort", "decoder_model_merged.ort", "tokens.txt"),
    // ===== 新增语种（原 9 条顺序保持不变，新增统一追加在后）=====
    // 离线（VAD 切段 + OfflineRecognizer）：泰语 zipformer transducer（int8）
    TH("th", "泰语", "thai-zipformer-offline", Kind.OFFLINE_TRANSDUCER, "zipformer2", 16000, 145L * 1024 * 1024,
            "encoder-epoch-12-avg-5.int8.onnx", "decoder-epoch-12-avg-5.int8.onnx", "joiner-epoch-12-avg-5.int8.onnx", "tokens.txt"),
    // 离线：越南语 zipformer transducer（int8）
    VI("vi", "越南语", "vietnamese-zipformer-offline-int8", Kind.OFFLINE_TRANSDUCER, "zipformer2", 16000, 65L * 1024 * 1024,
            "encoder-epoch-12-avg-8.int8.onnx", "decoder-epoch-12-avg-8.onnx", "joiner-epoch-12-avg-8.int8.onnx", "tokens.txt"),
    // 越南语精简：30M zipformer transducer（离线）
    VI_SMALL("vi_small", "越南语（精简）", "vietnamese-zipformer-30m-offline-int8", Kind.OFFLINE_TRANSDUCER, "zipformer2", 16000, 25L * 1024 * 1024,
            "encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt"),
    // Kroko 流式 zipformer2 transducer：葡萄牙语 / 意大利语 / 土耳其语 / 荷兰语 / 希伯来语 / 瑞典语
    PT("pt", "葡萄牙语", "portuguese-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    IT("it", "意大利语", "italian-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    // 离线：阿拉伯语 Moonshine base（.ort 量化模型）
    AR("ar", "阿拉伯语", "arabic-moonshine-base", Kind.MOONSHINE, "moonshine", 16000, 120L * 1024 * 1024,
            "encoder_model.ort", "decoder_model_merged.ort", "tokens.txt"),
    // 离线：印地语 Dolphin 多语言 CTC（标准 = small，精简 = base）
    HI("hi", "印地语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024,
            "model.int8.onnx", "tokens.txt"),
    HI_SMALL("hi_small", "印地语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024,
            "model.int8.onnx", "tokens.txt"),
    TR("tr", "土耳其语", "turkish-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    NL("nl", "荷兰语", "dutch-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    HE("he", "希伯来语", "hebrew-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    SV("sv", "瑞典语", "swedish-kroko-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 140L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),

    // ===== 扩展语言（2026-12-18）：Dolphin 多语种（标准=small，精简=base）+ 专用模型 =====
    // Dolphin 多语种：同一份数据集被多个语种共享，标准档 = hindi-dolphin-small-ctc，精简档 = hindi-dolphin-base-ctc
    ID("id", "印尼语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    ID_SMALL("id_small", "印尼语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MS("ms", "马来语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MS_SMALL("ms_small", "马来语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    FIL("fil", "菲律宾语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    FIL_SMALL("fil_small", "菲律宾语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    UR("ur", "乌尔都语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    UR_SMALL("ur_small", "乌尔都语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    TA("ta", "泰米尔语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    TA_SMALL("ta_small", "泰米尔语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    TE("te", "泰卢固语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    TE_SMALL("te_small", "泰卢固语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    GU("gu", "古吉拉特语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    GU_SMALL("gu_small", "古吉拉特语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MR("mr", "马拉地语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MR_SMALL("mr_small", "马拉地语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    PA("pa", "旁遮普语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    PA_SMALL("pa_small", "旁遮普语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    NE("ne", "尼泊尔语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    NE_SMALL("ne_small", "尼泊尔语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    SI("si", "僧伽罗语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    SI_SMALL("si_small", "僧伽罗语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    OR("or", "奥里亚语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    OR_SMALL("or_small", "奥里亚语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KS("ks", "克什米尔语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KS_SMALL("ks_small", "克什米尔语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MY("my", "缅甸语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MY_SMALL("my_small", "缅甸语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KM("km", "高棉语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KM_SMALL("km_small", "高棉语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    LO("lo", "老挝语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    LO_SMALL("lo_small", "老挝语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    JV("jv", "爪哇语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    JV_SMALL("jv_small", "爪哇语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    SU("su", "巽他语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    SU_SMALL("su_small", "巽他语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    PS("ps", "普什图语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    PS_SMALL("ps_small", "普什图语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    UG("ug", "维吾尔语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    UG_SMALL("ug_small", "维吾尔语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    UZ("uz", "乌兹别克语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    UZ_SMALL("uz_small", "乌兹别克语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KK("kk", "哈萨克语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KK_SMALL("kk_small", "哈萨克语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KY("ky", "吉尔吉斯语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    KY_SMALL("ky_small", "吉尔吉斯语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MN("mn", "蒙古语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    MN_SMALL("mn_small", "蒙古语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    TG("tg", "塔吉克语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    TG_SMALL("tg_small", "塔吉克语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    AZ("az", "阿塞拜疆语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    AZ_SMALL("az_small", "阿塞拜疆语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    BA("ba", "巴什基尔语", "hindi-dolphin-small-ctc", Kind.DOLPHIN, "", 16000, 220L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    BA_SMALL("ba_small", "巴什基尔语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    // 孟加拉语：专用流式 zipformer2（标准）+ Dolphin base（精简）
    BN("bn", "孟加拉语", "bengali-vosk-zipformer-streaming", Kind.TRANSDUCER, "zipformer2", 16000, 75L * 1024 * 1024,
            "encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"),
    BN_SMALL("bn_small", "孟加拉语（精简）", "hindi-dolphin-base-ctc", Kind.DOLPHIN, "", 16000, 95L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    // 波斯语：Shenava NeMo CTC 标准/精简
    FA("fa", "波斯语", "persian-shenava-koochik-ctc-int8", Kind.NEMO_CTC, "", 16000, 80L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    FA_SMALL("fa_small", "波斯语（精简）", "persian-shenava-rizeh-ctc-int8", Kind.NEMO_CTC, "", 16000, 25L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    // 乌克兰 / 波兰 / 白俄罗斯 / 克罗地亚：共用一份 NVIDIA NeMo 多语 FastConformer CTC
    UK("uk", "乌克兰语", "nemo-fastconformer-multi-20k-ctc-int8", Kind.NEMO_CTC, "", 16000, 85L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    PL("pl", "波兰语", "nemo-fastconformer-multi-20k-ctc-int8", Kind.NEMO_CTC, "", 16000, 85L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    BE("be", "白俄罗斯语", "nemo-fastconformer-multi-20k-ctc-int8", Kind.NEMO_CTC, "", 16000, 85L * 1024 * 1024, "model.int8.onnx", "tokens.txt"),
    HR("hr", "克罗地亚语", "nemo-fastconformer-multi-20k-ctc-int8", Kind.NEMO_CTC, "", 16000, 85L * 1024 * 1024, "model.int8.onnx", "tokens.txt");

    public enum Kind {
        ZIPFORMER_CTC,
        TRANSDUCER,
        TONE_CTC,
        WENET_CTC,
        MOONSHINE,
        OFFLINE_TRANSDUCER,
        DOLPHIN,
        NEMO_CTC;

        /** 离线模型：需要 VAD 切段 + OfflineRecognizer。 */
        public boolean isOffline() {
            return this == WENET_CTC || this == MOONSHINE
                    || this == OFFLINE_TRANSDUCER || this == DOLPHIN || this == NEMO_CTC;
        }
    }

    public final String code;
    public final String label;
    public final String dataset;
    public final Kind kind;
    /** sherpa 的 model_type：zipformer2 / zipformer2_ctc / 空=自动识别。 */
    public final String modelType;
    /** 模型要求的输入采样率（T-one 只吃 8k，其余 16k）。 */
    public final int sampleRate;
    /** 主模型文件的体积下限，用来挡住下载不完整/占位文件（原生层读取失败会直接 abort）。 */
    private final long minPrimaryBytes;
    private final String[] files;

    AsrCatalog(String code, String label, String dataset, Kind kind, String modelType, int sampleRate, long minPrimaryBytes, String... files) {
        this.code = code;
        this.label = label;
        this.dataset = dataset;
        this.kind = kind;
        this.modelType = modelType;
        this.sampleRate = sampleRate;
        this.minPrimaryBytes = minPrimaryBytes;
        this.files = files;
    }

    public static AsrCatalog fromCode(String code) {
        if (code != null) {
            for (AsrCatalog model : values()) {
                if (model.code.equalsIgnoreCase(code)) return model;
            }
        }
        return ZH;
    }

    public static List<AsrCatalog> all() {
        List<AsrCatalog> list = new ArrayList<>();
        for (AsrCatalog model : values()) list.add(model);
        return list;
    }

    /** 第 index 个模型文件名（顺序：encoder, decoder, joiner, tokens 或 model, tokens）。 */
    public String fileName(int index) {
        return files[index];
    }

    /** 模型文件是否齐全（只判断文件，不加载）。 */
    public boolean isInstalled(File dir) {
        if (dir == null) return false;
        for (String name : files) {
            File file = new File(dir, name);
            if (!file.isFile() || file.length() <= 0) return false;
        }
        File primary = new File(dir, files[0]);
        return primary.length() >= minPrimaryBytes;
    }
}
