/* libcurl is linked statically from the Harmony Ktor engine and does not define these
 * websocket entry points. OSS does not use websockets; the stubs keep liboss.so loadable.
 */
void *curl_ws_meta(void *curl) {
    (void)curl;
    return 0;
}

int curl_ws_send(
    void *curl,
    const void *buffer,
    unsigned long buflen,
    unsigned long *sent,
    long long fragsize,
    unsigned int flags
) {
    (void)curl;
    (void)buffer;
    (void)buflen;
    (void)sent;
    (void)fragsize;
    (void)flags;
    return 1;
}
