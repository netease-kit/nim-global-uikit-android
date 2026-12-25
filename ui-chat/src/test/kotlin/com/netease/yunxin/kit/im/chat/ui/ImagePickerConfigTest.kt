/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.common.picturechoose.LanguageType
import com.netease.yunxin.kit.im.chat.ui.picker.NIMImagePickerConfig
import com.netease.yunxin.kit.im.chat.ui.picker.languageTypeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two common mistakes with image selectors。
 *
 * ## 1. language mapping
 *
 * Project support**Switch language at runtime**，And `PictureSelector` The title is drawn by itself。
 * If the wrong language value is passed，User switches app to Arabic、The selector title is still in Chinese——
 * This is the most typical「semi-translation」experience，And it was only exposed after cutting the language。
 *
 * ## 2. Configuration verification
 *
 * `maxSelectCount = 0` will let PictureSelector Enter radio selection mode or directly exception。
 * This kind of configuration error must be solved during the development period，It cannot be changed quietly to another value.。
 */
class ImagePickerConfigTest {

    @Test
    fun `中文映射正确`() {
        assertEquals(LanguageType.CHINESE, languageTypeOf("zh"))
    }

    @Test
    fun `英文映射正确`() {
        assertEquals(LanguageType.ENGLISH, languageTypeOf("en"))
    }

    @Test
    fun `法语映射正确`() {
        assertEquals(LanguageType.FRANCE, languageTypeOf("fr"))
    }

    @Test
    fun `日语映射正确`() {
        assertEquals(LanguageType.JAPAN, languageTypeOf("ja"))
    }

    @Test
    fun `阿语映射正确`() {
        // Arabic is RTL，PictureSelector The internal layout will be flipped；
        // Passing the wrong value is not just a copywriting error，The layout direction can also be wrong
        assertEquals(LanguageType.AR, languageTypeOf("ar"))
    }

    @Test
    fun `未支持的语言回落英文`() {
        assertEquals(LanguageType.ENGLISH, languageTypeOf("ko"))
        assertEquals(LanguageType.ENGLISH, languageTypeOf(""))
    }

    @Test
    fun `默认配置与老工程一致`() {
        val config = NIMImagePickerConfig()
        // These three default values come from the old project MediaChooseConfig，Cannot be changed at will
        assertEquals(9, config.maxSelectCount)
        assertEquals(false, config.onlyImage)
        assertEquals(true, config.originalImage)
    }

    @Test
    fun `聊天图片预设只选图`() {
        val config = NIMImagePickerConfig.CHAT_IMAGES
        assertTrue(config.onlyImage)
        assertEquals(9, config.maxSelectCount)
    }

    @Test
    fun `聊天视频预设单选`() {
        val config = NIMImagePickerConfig.CHAT_VIDEO
        assertEquals(1, config.maxSelectCount)
        // Videos must be able to select videos，So we can’t just picture
        assertEquals(false, config.onlyImage)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `张数为 0 时构造失败`() {
        NIMImagePickerConfig(maxSelectCount = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `视频时长为 0 时构造失败`() {
        NIMImagePickerConfig(maxVideoDurationSec = 0)
    }

    @Test
    fun `copy 只改一项其余继承`() {
        val custom = NIMImagePickerConfig.CHAT_IMAGES.copy(maxSelectCount = 3)
        assertEquals(3, custom.maxSelectCount)
        // The remaining fields should remain CHAT_IMAGES value
        assertTrue(custom.onlyImage)
        assertEquals(true, custom.originalImage)
    }
}
