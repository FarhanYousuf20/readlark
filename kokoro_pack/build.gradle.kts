// SPDX-License-Identifier: Apache-2.0
// Play Asset Delivery on-demand pack for the `play` flavor (P5-03): one voice model, verified at build.
plugins {
    alias(libs.plugins.android.asset.pack)
}

assetPack {
    packName.set("kokoro_pack")
    dynamicDelivery {
        deliveryType.set("on-demand")
    }
}

extra["readlark.pack"] = "kokoro_pack"
apply(from = rootProject.file("gradle/model-pack.gradle.kts"))
