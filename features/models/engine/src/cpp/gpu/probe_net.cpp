#include "gpu/probe_net.h"

#include <datareader.h>

#include <cmath>
#include <cstring>

#include "nets/net_options.h"

float ProbeValues::next() {
    state = state * 1664525u + 1013904223u;
    return static_cast<float>(state >> 8) / 8388608.f - 1.f;
}

void ProbeWeights::convolution(int outputs, int inputs) {
    tagged(outputs * inputs, 1.f / std::sqrt(static_cast<float>(inputs)));
    plain(outputs, 0.05f);
}

void ProbeWeights::matrix(int outputs, int inputs) {
    tagged(outputs * inputs, 1.f / std::sqrt(static_cast<float>(inputs)));
    tagged(outputs, 0.05f);
}

void ProbeWeights::attention(int width) {
    // Query, key, value and output projections, each a matrix then a bias.
    for (int i = 0; i < 4; i++) {
        tagged(width * width, 1.f / std::sqrt(static_cast<float>(width)));
        plain(width, 0.05f);
    }
}

void ProbeWeights::layerNorm(int size) {
    plain(size, 0.1f, 1.f);
    plain(size, 0.1f);
}

void ProbeWeights::tagged(int count, float scale) {
    // A zero tag marks the weights that follow as plain fp32.
    words.push_back(0);
    plain(count, scale);
}

void ProbeWeights::plain(int count, float scale, float offset) {
    for (int i = 0; i < count; i++) push(offset + values.next() * scale);
}

void ProbeWeights::push(float value) {
    uint32_t word;
    std::memcpy(&word, &value, sizeof(word));
    words.push_back(word);
}

bool loadProbe(ncnn::Net& net, const char* param, const ProbeWeights& weights, int threads, bool halfPrecision, bool gpu) {
    configureNet(net.opt, threads, halfPrecision, gpu);
    if (net.opt.use_vulkan_compute != gpu) return false;
    if (net.load_param_mem(param) != 0) return false;
    const auto* memory = reinterpret_cast<const unsigned char*>(weights.data().data());
    ncnn::DataReaderFromMemory reader(memory, weights.data().size() * sizeof(uint32_t));
    return net.load_model(reader) == 0;
}
