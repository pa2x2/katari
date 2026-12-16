#include <cstdio>
#include <jni.h>
#include <net.h>

#include "bindings/java_exceptions.h"
#include "bindings/java_strings.h"
#include "bindings/native_names.h"
#include "nets/net_options.h"
#include "layers/custom_layers.h"

// A graph or weights may start partway into a file, after what the app keeps with them.
static FILE* openAt(const char* path, jlong offset) {
    FILE* file = fopen(path, "rb");
    if (file != nullptr && fseek(file, static_cast<long>(offset), SEEK_SET) != 0) {
        fclose(file);
        return nullptr;
    }
    return file;
}

static bool loadGraph(ncnn::Net& net, const char* path, jlong offset) {
    FILE* file = openAt(path, offset);
    if (file == nullptr) return false;
    bool loaded = net.load_param(file) == 0;
    fclose(file);
    return loaded;
}

static bool loadWeights(ncnn::Net& net, const char* path, jlong offset) {
    FILE* file = openAt(path, offset);
    if (file == nullptr) return false;
    bool loaded = net.load_model(file) == 0;
    fclose(file);
    return loaded;
}

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(createNet)(JNIEnv* env, jclass, jstring param, jlong paramOffset,
                                                          jstring weights, jlong weightsOffset, jint threads,
                                                          jboolean halfPrecision, jboolean gpu) {
    Utf8String paramPath(env, param);
    Utf8String weightsPath(env, weights);
    if (paramPath.get() == nullptr || weightsPath.get() == nullptr) return 0;
    auto* net = new ncnn::Net();
    configureNet(net->opt, threads, halfPrecision, gpu);
    registerCustomLayers(*net);
    if (!loadGraph(*net, paramPath.get(), paramOffset)) {
        delete net;
        throwIllegalState(env, "ncnn can't load the graph %s", paramPath.get());
        return 0;
    }
    if (!loadWeights(*net, weightsPath.get(), weightsOffset)) {
        delete net;
        throwIllegalState(env, "ncnn can't load the weights %s", weightsPath.get());
        return 0;
    }
    return reinterpret_cast<jlong>(net);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(destroyNet)(JNIEnv*, jclass, jlong net) {
    delete reinterpret_cast<ncnn::Net*>(net);
}
