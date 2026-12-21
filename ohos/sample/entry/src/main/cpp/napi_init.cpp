#include "napi/native_api.h"
#include <string>
#include <vector>

extern "C" int oss_invoke(
    const char *op,
    const char *region,
    const char *endpoint,
    const char *bucket,
    const char *key,
    const char *accessKeyId,
    const char *accessKeySecret,
    const char *securityToken,
    const char *body,
    const char *prefix,
    const char *filePath,
    const char *partSize,
    const char *concurrency,
    char *out,
    int outSize);

static std::string Arg(napi_env env, napi_value value) {
    size_t length = 0;
    napi_get_value_string_utf8(env, value, nullptr, 0, &length);
    std::string text(length, '\0');
    if (length > 0) {
        napi_get_value_string_utf8(env, value, &text[0], length + 1, &length);
    }
    return text;
}

static napi_value Invoke(napi_env env, napi_callback_info info) {
    size_t argc = 13;
    napi_value args[13] = {nullptr};
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    if (argc < 13) {
        napi_throw_error(env, nullptr, "oss invoke expects 13 strings");
        return nullptr;
    }
    std::string op = Arg(env, args[0]);
    std::string region = Arg(env, args[1]);
    std::string endpoint = Arg(env, args[2]);
    std::string bucket = Arg(env, args[3]);
    std::string key = Arg(env, args[4]);
    std::string accessKeyId = Arg(env, args[5]);
    std::string accessKeySecret = Arg(env, args[6]);
    std::string securityToken = Arg(env, args[7]);
    std::string body = Arg(env, args[8]);
    std::string prefix = Arg(env, args[9]);
    std::string filePath = Arg(env, args[10]);
    std::string partSize = Arg(env, args[11]);
    std::string concurrency = Arg(env, args[12]);

    std::vector<char> out(65536, '\0');
    oss_invoke(
        op.c_str(),
        region.c_str(),
        endpoint.c_str(),
        bucket.c_str(),
        key.c_str(),
        accessKeyId.c_str(),
        accessKeySecret.c_str(),
        securityToken.c_str(),
        body.c_str(),
        prefix.c_str(),
        filePath.c_str(),
        partSize.c_str(),
        concurrency.c_str(),
        out.data(),
        static_cast<int>(out.size()));

    napi_value result;
    napi_create_string_utf8(env, out.data(), NAPI_AUTO_LENGTH, &result);
    return result;
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports) {
    napi_property_descriptor desc[] = {
        {"invoke", nullptr, Invoke, nullptr, nullptr, nullptr, napi_default, nullptr},
    };
    napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
    return exports;
}
EXTERN_C_END

static napi_module ossModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "entry",
    .nm_priv = nullptr,
    .reserved = {0},
};

extern "C" __attribute__((constructor)) void RegisterOssModule(void) {
    napi_module_register(&ossModule);
}
