@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class,
)

package com.aliyun.kotlin.sdk.service.oss2.ohos

import com.aliyun.kotlin.sdk.service.oss2.ClientConfiguration
import com.aliyun.kotlin.sdk.service.oss2.OSSClient
import com.aliyun.kotlin.sdk.service.oss2.PresignOptions
import com.aliyun.kotlin.sdk.service.oss2.credentials.StaticCredentialsProvider
import com.aliyun.kotlin.sdk.service.oss2.exceptions.ServiceException
import com.aliyun.kotlin.sdk.service.oss2.models.CreateBucketConfiguration
import com.aliyun.kotlin.sdk.service.oss2.models.DeleteBucketRequest
import com.aliyun.kotlin.sdk.service.oss2.models.DeleteObjectRequest
import com.aliyun.kotlin.sdk.service.oss2.models.GetObjectRequest
import com.aliyun.kotlin.sdk.service.oss2.models.HeadObjectRequest
import com.aliyun.kotlin.sdk.service.oss2.models.ListObjectsV2Request
import com.aliyun.kotlin.sdk.service.oss2.models.PutBucketRequest
import com.aliyun.kotlin.sdk.service.oss2.models.PutObjectRequest
import com.aliyun.kotlin.sdk.service.oss2.types.ByteStream
import com.aliyun.kotlin.sdk.service.oss2.types.toByteArray
import kotlin.native.CName
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.set
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Clock
import kotlinx.io.files.Path
import platform.posix.O_CREAT
import platform.posix.O_TRUNC
import platform.posix.O_WRONLY
import platform.posix.close
import platform.posix.open
import platform.posix.pwrite

@CName("oss_invoke")
public fun ossInvoke(
    op: CPointer<ByteVar>?,
    region: CPointer<ByteVar>?,
    endpoint: CPointer<ByteVar>?,
    bucket: CPointer<ByteVar>?,
    key: CPointer<ByteVar>?,
    accessKeyId: CPointer<ByteVar>?,
    accessKeySecret: CPointer<ByteVar>?,
    securityToken: CPointer<ByteVar>?,
    body: CPointer<ByteVar>?,
    prefix: CPointer<ByteVar>?,
    filePath: CPointer<ByteVar>?,
    partSize: CPointer<ByteVar>?,
    concurrency: CPointer<ByteVar>?,
    out: CPointer<ByteVar>?,
    outSize: Int,
): Int {
    val text = try {
        runBlocking {
            invoke(
                op = op.orEmpty(),
                region = region.orEmpty(),
                endpoint = endpoint.orEmpty(),
                bucket = bucket.orEmpty(),
                key = key.orEmpty(),
                accessKeyId = accessKeyId.orEmpty(),
                accessKeySecret = accessKeySecret.orEmpty(),
                securityToken = securityToken.orEmpty(),
                body = body.orEmpty(),
                prefix = prefix.orEmpty(),
                filePath = filePath.orEmpty(),
                partSize = partSize.orEmpty(),
                concurrency = concurrency.orEmpty(),
            )
        }
    } catch (t: Throwable) {
        describe(op.orEmpty(), t)
    }
    return writeCString(out, outSize, text)
}

private fun CPointer<ByteVar>?.orEmpty(): String = this?.toKString() ?: ""

private suspend fun invoke(
    op: String,
    region: String,
    endpoint: String,
    bucket: String,
    key: String,
    accessKeyId: String,
    accessKeySecret: String,
    securityToken: String,
    body: String,
    prefix: String,
    filePath: String,
    partSize: String,
    concurrency: String,
): String {
    val client = OSSClient.create(ClientConfiguration.loadDefault().apply {
        this.region = region
        if (endpoint.isNotEmpty()) {
            this.endpoint = endpoint
        }
        credentialsProvider = StaticCredentialsProvider(
            accessKeyId,
            accessKeySecret,
            securityToken.ifEmpty { null },
        )
    })
    client.use {
        return when (op) {
            "PutBucket" -> putBucket(it, bucket)
            "DeleteBucket" -> deleteBucket(it, bucket)
            "ListObjects" -> listObjects(it, bucket, prefix)
            "PutObject" -> putObject(it, bucket, key, body, filePath)
            "GetObject" -> getObject(it, bucket, key)
            "GetObjectToFile" -> getObjectToFile(it, bucket, key, filePath)
            "DownloadParts" -> downloadParts(it, bucket, key, filePath, partSize, concurrency)
            "HeadObject" -> headObject(it, bucket, key)
            "DeleteObject" -> deleteObject(it, bucket, key)
            "PresignPut" -> presignPut(it, bucket, key)
            "PresignGet" -> presignGet(it, bucket, key)
            "PresignHead" -> presignHead(it, bucket, key)
            else -> "request failed\nunknown operation $op"
        }
    }
}

private suspend fun putBucket(client: OSSClient, bucket: String): String {
    val result = client.putBucket(PutBucketRequest {
        this.bucket = bucket
        acl = "private"
        createBucketConfiguration = CreateBucketConfiguration { storageClass = "Standard" }
    })
    return "created $bucket\nstatus: ${result.statusCode}\nrequestId: ${result.requestId}"
}

private suspend fun deleteBucket(client: OSSClient, bucket: String): String {
    val result = client.deleteBucket(DeleteBucketRequest { this.bucket = bucket })
    return "deleted $bucket\nstatus: ${result.statusCode}"
}

private suspend fun listObjects(client: OSSClient, bucket: String, prefix: String): String {
    val result = client.listObjectsV2(ListObjectsV2Request {
        this.bucket = bucket
        this.prefix = prefix
        maxKeys = 100
    })
    val lines = result.contents.orEmpty().map { entry ->
        "${entry.key}  ${entry.size ?: 0} B"
    }
    if (lines.isEmpty()) {
        return "prefix $prefix: no keys"
    }
    return "prefix $prefix: ${lines.size} keys\n${lines.joinToString("\n")}"
}

private suspend fun putObject(
    client: OSSClient,
    bucket: String,
    key: String,
    body: String,
    filePath: String,
): String {
    val result = client.putObject(PutObjectRequest {
        this.bucket = bucket
        this.key = key
        this.body = if (filePath.isNotEmpty()) {
            ByteStream.fromFile(Path(filePath))
        } else {
            ByteStream.fromString(body)
        }
    })
    return "uploaded $key\netag: ${result.eTag}\nrequestId: ${result.requestId}"
}

private suspend fun getObject(client: OSSClient, bucket: String, key: String): String {
    val result = client.getObject(GetObjectRequest {
        this.bucket = bucket
        this.key = key
    })
    val text = result.body?.toByteArray()?.decodeToString() ?: ""
    result.close()
    val shown = if (text.length > 512) text.substring(0, 512) + " …" else text
    return "downloaded $key into memory\ncontentType: ${result.contentType}\nbody:\n$shown"
}

private suspend fun getObjectToFile(client: OSSClient, bucket: String, key: String, filePath: String): String {
    val result = client.getObjectToFile(GetObjectRequest {
        this.bucket = bucket
        this.key = key
    }, Path(filePath))
    result.close()
    return "downloaded $key to $filePath\nstatus: ${result.statusCode}"
}

private suspend fun downloadParts(
    client: OSSClient,
    bucket: String,
    key: String,
    filePath: String,
    partSizeText: String,
    concurrencyText: String,
): String {
    val head = client.headObject(HeadObjectRequest {
        this.bucket = bucket
        this.key = key
    })
    val size = head.contentLength ?: return "对象没有 Content-Length，不能分片"
    val partSize = partSize(size, partSizeText)
    val workers = concurrency(concurrencyText)
    if (size == 0L) {
        writeAt(filePath, 0, ByteArray(0), truncate = true)
        return "downloaded $key to $filePath\nsize: 0\nparts: 0"
    }
    var offset = 0L
    var parts = 0
    var truncate = true
    while (offset < size) {
        val length = minOf(partSize, size - offset)
        val end = offset + length - 1
        val result = client.getObject(GetObjectRequest {
            this.bucket = bucket
            this.key = key
            range = "bytes=$offset-$end"
        })
        val bytes = result.body?.toByteArray() ?: ByteArray(0)
        result.close()
        writeAt(filePath, offset, bytes, truncate)
        truncate = false
        offset += length
        parts += 1
    }
    return "downloaded $key to $filePath\nsize: $size\npartSize: $partSize\nparts: $parts\nconcurrency: $workers"
}

private suspend fun headObject(client: OSSClient, bucket: String, key: String): String {
    val result = client.headObject(HeadObjectRequest {
        this.bucket = bucket
        this.key = key
    })
    return "metadata for $key\netag: ${result.eTag}\nlastModified: ${result.lastModified}\nstorageClass: ${result.storageClass}"
}

private suspend fun deleteObject(client: OSSClient, bucket: String, key: String): String {
    val result = client.deleteObject(DeleteObjectRequest {
        this.bucket = bucket
        this.key = key
    })
    return "deleted $key\nstatus: ${result.statusCode}"
}

private fun presignOptions(): PresignOptions = PresignOptions {
    expirationInEpoch = Clock.System.now().epochSeconds + 600
}

private suspend fun presignPut(client: OSSClient, bucket: String, key: String): String {
    val result = client.presign(PutObjectRequest {
        this.bucket = bucket
        this.key = key
    }, presignOptions())
    return result.method + "\n" + result.url
}

private suspend fun presignGet(client: OSSClient, bucket: String, key: String): String {
    val result = client.presign(GetObjectRequest {
        this.bucket = bucket
        this.key = key
    }, presignOptions())
    return result.method + "\n" + result.url
}

private suspend fun presignHead(client: OSSClient, bucket: String, key: String): String {
    val result = client.presign(HeadObjectRequest {
        this.bucket = bucket
        this.key = key
    }, presignOptions())
    return result.method + "\n" + result.url
}

private fun partSize(objectSize: Long, text: String): Long {
    val parsed = text.toLongOrNull()
    if (parsed != null && parsed >= 1L) {
        return minOf(parsed, objectSize)
    }
    val tenth = objectSize / 10
    return if (tenth >= 1L) tenth else 1L
}

private fun concurrency(text: String): Int {
    val parsed = text.toIntOrNull()
    return if (parsed != null && parsed >= 1) parsed else 1
}

private fun writeAt(path: String, offset: Long, data: ByteArray, truncate: Boolean) {
    val flags = if (truncate) O_WRONLY or O_CREAT or O_TRUNC else O_WRONLY or O_CREAT
    val fd = open(path, flags, 438)
    if (fd < 0) {
        throw IllegalStateException("open $path failed")
    }
    try {
        if (data.isEmpty()) return
        data.usePinned { pinned ->
            val written = pwrite(fd, pinned.addressOf(0), data.size.toULong(), offset)
            if (written < 0) {
                throw IllegalStateException("write $path failed")
            }
        }
    } finally {
        close(fd)
    }
}

private fun describe(op: String, t: Throwable): String {
    val service = findService(t)
    if (service != null) {
        return "request failed\noperation: $op\ncode: ${service.errorCode}\nmessage: ${service.errorMessage}\nrequestId: ${service.requestId}\nstatusCode: ${service.statusCode}"
    }
    return "request failed\noperation: $op\n${t::class.simpleName}: ${t.message}"
}

private fun findService(t: Throwable): ServiceException? {
    var current: Throwable? = t
    while (current != null) {
        if (current is ServiceException) return current
        current = current.cause
    }
    return null
}

private fun writeCString(out: CPointer<ByteVar>?, outSize: Int, text: String): Int {
    if (out == null || outSize <= 1) return -1
    val bytes = text.encodeToByteArray()
    val count = minOf(bytes.size, outSize - 1)
    for (index in 0 until count) {
        out[index] = bytes[index]
    }
    out[count] = 0
    return 0
}
