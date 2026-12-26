plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName = "gemma_mmproj"
    dynamicDelivery {
        // on-demand: تُجلب من متجر جوجل بلاي عند بدء «إعداد الذكاء المحلي» دون أي رابط خارجي.
        deliveryType = "on-demand"
    }
}
