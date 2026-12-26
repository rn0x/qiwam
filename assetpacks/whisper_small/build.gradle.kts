plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName = "whisper_small"
    dynamicDelivery {
        // fast-follow: يُنزَّل تلقائياً من متجر جوجل بلاي بعد التثبيت (190MB) — بلا رابط خارجي.
        deliveryType = "fast-follow"
    }
}
