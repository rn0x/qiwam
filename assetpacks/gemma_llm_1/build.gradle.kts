plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName = "gemma_llm_1"
    dynamicDelivery {
        // الجزء 1 من نموذج Gemma 4 E2B (1.40GB) — تحت حد Play للحزمة الواحدة (1.5GB).
        deliveryType = "on-demand"
    }
}
