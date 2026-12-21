package com.nabincleaner.app

import com.nabincleaner.app.util.FormatUtils
import com.nabincleaner.app.util.StorageUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatUtilsTest {
    @Test fun bytesShort_zero() { assertEquals("0 B", FormatUtils.bytesShort(0)) }
    @Test fun bytesShort_kb() { assertEquals("1.0 KB", FormatUtils.bytesShort(1024)) }
    @Test fun percent_clamped() { assertEquals(100, FormatUtils.percent(200, 100)) }
    @Test fun tempDetection_works() { assertTrue(StorageUtils.isProbablyTemp("photo.tmp")) }
}
