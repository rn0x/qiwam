plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName = "gemma_llm_2"
    dynamicDelivery {
        // الجزء 2 من نموذج Gemma 4 E2B (1.40GB) — تحت حد Play للحزمة الواحدة (1.5GB).
        deliveryType = "on-demand"
    }
}
