#include "gpu/gpu_check.h"

#include <net.h>

#include <algorithm>
#include <cmath>

#include "gpu/gpu_instance.h"
#include "gpu/gpu_speed.h"
#include "gpu/probe_net.h"

namespace {

// The layers models lean on: activated and depthwise convolutions, residual adds, pooling, resizing and pixel shuffle
// as upscalers use them, and layer norm, softmax and matrix products as transformers use them.
constexpr const char* kProbe = R"(7767517
18 22
Input in 0 1 in 0=48 1=48 2=3
Convolution head 1 1 in head 0=32 1=3 4=1 5=1 6=864 9=2 -23310=1,1.000000e-01
Split head_split 1 2 head head_a head_b
Convolution body 1 1 head_a body 0=32 1=3 4=1 5=1 6=9216 9=1
ConvolutionDepthWise depthwise 1 1 body depthwise 0=32 1=3 4=1 5=1 6=288 7=32
BinaryOp residual 2 1 head_b depthwise residual 0=0
Split residual_split 1 2 residual residual_a residual_b
Pooling pool 1 1 residual_a pool 0=0 1=2 2=2
Split pool_split 1 2 pool pool_a pool_b
Interp upsample 1 1 pool_a upsample 0=2 1=2.000000e+00 2=2.000000e+00
BinaryOp skip 2 1 upsample residual_b skip 0=0
Convolution tail 1 1 skip tail 0=12 1=3 4=1 5=1 6=3456
PixelShuffle shuffle 1 1 tail image 0=2
Reshape tokens 1 1 pool_b tokens 0=576 1=32
LayerNorm norm 1 1 tokens norm 0=576 1=1.000000e-05 2=1
Softmax attention 1 1 norm attention 0=1 1=1
Split attention_split 1 2 attention attention_a attention_b
Gemm scores 2 1 attention_a attention_b scores 3=1
)";

constexpr int kInputSize = 48;
constexpr int kInputChannels = 3;
constexpr int kKernelArea = 9;
constexpr int kTokenWidth = 576;

struct Outputs {
    ncnn::Mat image;
    ncnn::Mat scores;
};

bool run(bool gpu, const ProbeWeights& weights, const ncnn::Mat& input, Outputs& outputs) {
    ncnn::Net net;
    if (!loadProbe(net, kProbe, weights, 2, false, gpu)) return false;
    ncnn::Extractor extractor = net.create_extractor();
    ncnn::Mat image;
    ncnn::Mat scores;
    if (extractor.input("in", input) != 0 || extractor.extract("image", image) != 0 ||
        extractor.extract("scores", scores) != 0) {
        return false;
    }
    // The net's pool allocated these, and it goes with the net.
    outputs.image = image.clone();
    outputs.scores = scores.clone();
    return true;
}

bool agree(const ncnn::Mat& expected, const ncnn::Mat& actual) {
    if (expected.empty() || actual.elemsize != sizeof(float) || expected.elemsize != sizeof(float) ||
        expected.dims != actual.dims || expected.w != actual.w || expected.h != actual.h || expected.d != actual.d ||
        expected.c != actual.c) {
        return false;
    }
    const int size = expected.w * expected.h * expected.d;
    float largest = 0.f;
    float difference = 0.f;
    for (int q = 0; q < expected.c; q++) {
        const float* wanted = expected.channel(q);
        const float* got = actual.channel(q);
        for (int i = 0; i < size; i++) {
            if (!std::isfinite(got[i])) return false;
            largest = std::max(largest, std::fabs(wanted[i]));
            difference = std::max(difference, std::fabs(wanted[i] - got[i]));
        }
    }
    return difference <= 1e-3f * std::max(1.f, largest);
}

}  // namespace

GpuCheck checkGpu(int threads) {
    if (!gpuAvailable()) return GpuCheck::NoDevice;
    ProbeValues values;
    ProbeWeights weights(values);
    weights.convolution(32, kInputChannels * kKernelArea);
    weights.convolution(32, 32 * kKernelArea);
    weights.convolution(32, kKernelArea);
    weights.convolution(12, 32 * kKernelArea);
    weights.layerNorm(kTokenWidth);
    ncnn::Mat input(kInputSize, kInputSize, kInputChannels);
    for (int q = 0; q < input.c; q++) {
        float* channel = input.channel(q);
        for (int i = 0; i < kInputSize * kInputSize; i++) channel[i] = (values.next() + 1.f) / 2.f;
    }
    Outputs cpu;
    Outputs gpu;
    if (!run(false, weights, input, cpu) || !run(true, weights, input, gpu)) return GpuCheck::Failed;
    if (!agree(cpu.image, gpu.image) || !agree(cpu.scores, gpu.scores)) return GpuCheck::Mismatch;
    switch (compareGpuSpeed(threads)) {
        case GpuSpeed::Faster:
            return GpuCheck::Passed;
        case GpuSpeed::Slower:
            return GpuCheck::Slower;
        case GpuSpeed::Failed:
            break;
    }
    return GpuCheck::Failed;
}
