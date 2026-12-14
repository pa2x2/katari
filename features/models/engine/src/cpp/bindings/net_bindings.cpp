#include <jni.h>
#include <net.h>

#include "bindings/java_exceptions.h"
#include "bindings/java_strings.h"
#include "bindings/native_names.h"
#include "nets/net_options.h"
#include "layers/custom_layers.h"

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(createNet)(JNIEnv* env, jclass, jstring param, jstring weights,
                                                          jint threads, jboolean halfPrecision, jboolean gpu) {
    Utf8String paramPath(env, param);
    Utf8String weightsPath(env, weights);
    if (paramPath.get() == nullptr || weightsPath.get() == nullptr) return 0;
    auto* net = new ncnn::Net();
    configureNet(net->opt, threads, halfPrecision, gpu);
    registerCustomLayers(*net);
    if (net->load_param(paramPath.get()) != 0) {
        delete net;
        throwIllegalState(env, "ncnn can't load the graph %s", paramPath.get());
        return 0;
    }
    if (net->load_model(weightsPath.get()) != 0) {
        delete net;
        throwIllegalState(env, "ncnn can't load the weights %s", weightsPath.get());
        return 0;
    }
    return reinterpret_cast<jlong>(net);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(destroyNet)(JNIEnv*, jclass, jlong net) {
    delete reinterpret_cast<ncnn::Net*>(net);
}
