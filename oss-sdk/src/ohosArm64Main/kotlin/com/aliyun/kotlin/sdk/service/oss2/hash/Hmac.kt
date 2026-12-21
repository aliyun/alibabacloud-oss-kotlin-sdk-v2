package com.aliyun.kotlin.sdk.service.oss2.hash

internal fun hmac(
    key: ByteArray,
    message: ByteArray,
    blockSize: Int,
    digest: (ByteArray) -> ByteArray,
): ByteArray {
    val normalized = if (key.size > blockSize) digest(key) else key
    val padded = ByteArray(blockSize)
    normalized.copyInto(padded)
    val ipad = ByteArray(blockSize) { (padded[it].toInt() xor 0x36).toByte() }
    val opad = ByteArray(blockSize) { (padded[it].toInt() xor 0x5c).toByte() }
    return digest(opad + digest(ipad + message))
}
