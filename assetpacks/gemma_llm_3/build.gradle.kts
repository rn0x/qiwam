plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName = "gemma_llm_3"
    dynamicDelivery {
        // الجزء 3 من نموذج Gemma 4 E2B (549.5MB) — تحت حد Play للحزمة الواحدة (1.5GB).
        deliveryType = "on-demand"
    }
}
