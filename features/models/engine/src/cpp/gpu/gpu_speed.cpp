#include "gpu/gpu_speed.h"

#include <algorithm>
#include <chrono>

#include "gpu/probe_net.h"

namespace {

// Sized like the work models do: an upscaler's 3x3 convolutions over a tile, and an encoder layer over ViT's 197
// tokens. A GPU can pass the result check and still be several times slower than the CPU, as the Pixel 6a's Mali is.
constexpr const char* kWorkload = R"(7767517
12 12
Input image 0 1 image 0=128 1=128 2=3
Convolution stem 1 1 image stem 0=48 1=3 4=1 5=1 6=1296 9=1
Convolution body1 1 1 stem body1 0=48 1=3 4=1 5=1 6=20736 9=1
Convolution body2 1 1 body1 body2 0=48 1=3 4=1 5=1 6=20736 9=1
Convolution body3 1 1 body2 body3 0=48 1=3 4=1 5=1 6=20736 9=1
Convolution features 1 1 body3 features 0=48 1=3 4=1 5=1 6=20736 9=1
Input tokens 0 1 tokens 0=384 1=197
LayerNorm norm 1 1 tokens norm 0=384 1=1.000000e-05 2=1
MultiHeadAttention attention 1 1 norm attention 0=384 1=6 2=147456 3=384 4=384
Gemm expand 1 1 attention expand 2=0 3=1 4=0 5=1 6=1 7=0 8=1536 9=384 10=4
GELU activation 1 1 expand activation
Gemm encoded 1 1 activation encoded 2=0 3=1 4=0 5=1 6=1 7=0 8=384 9=1536 10=4
)";

constexpr int kImageSize = 128;
constexpr int kChannels = 48;
constexpr int kKernelArea = 9;
constexpr int kTokens = 197;
constexpr int kWidth = 384;
constexpr int kHidden = 1536;
constexpr int kTimedRuns = 2;

bool runOnce(ncnn::Net& net, const ncnn::Mat& image, const ncnn::Mat& tokens) {
    ncnn::Extractor extractor = net.create_extractor();
    ncnn::Mat features;
    ncnn::Mat encoded;
    return extractor.input("image", image) == 0 && extractor.input("tokens", tokens) == 0 &&
           extractor.extract("features", features) == 0 && extractor.extract("encoded", encoded) == 0;
}

/** The fastest of [kTimedRuns] runs after one that warms the net up, or a negative time when it can't run. */
double secondsPerRun(bool gpu, int threads, const ProbeWeights& weights, const ncnn::Mat& image,
                     const ncnn::Mat& tokens) {
    ncnn::Net net;
    // On the CPU models run in fp16, as they load there.
    if (!loadProbe(net, kWorkload, weights, threads, true, gpu) || !runOnce(net, image, tokens)) return -1.0;
    double best = -1.0;
    for (int i = 0; i < kTimedRuns; i++) {
        const auto started = std::chrono::steady_clock::now();
        if (!runOnce(net, image, tokens)) return -1.0;
        const double seconds = std::chrono::duration<double>(std::chrono::steady_clock::now() - started).count();
        best = best < 0.0 ? seconds : std::min(best, seconds);
    }
    return best;
}

}  // namespace

GpuSpeed compareGpuSpeed(int threads) {
    ProbeValues values;
    ProbeWeights weights(values);
    weights.convolution(kChannels, 3 * kKernelArea);
    for (int i = 0; i < 4; i++) weights.convolution(kChannels, kChannels * kKernelArea);
    weights.layerNorm(kWidth);
    weights.attention(kWidth);
    weights.matrix(kHidden, kWidth);
    weights.matrix(kWidth, kHidden);
    ncnn::Mat image(kImageSize, kImageSize, 3);
    ncnn::Mat tokens(kWidth, kTokens);
    image.fill(0.5f);
    tokens.fill(0.25f);
    const double cpu = secondsPerRun(false, threads, weights, image, tokens);
    const double gpu = secondsPerRun(true, threads, weights, image, tokens);
    if (cpu < 0.0 || gpu < 0.0) return GpuSpeed::Failed;
    return gpu < cpu ? GpuSpeed::Faster : GpuSpeed::Slower;
}
