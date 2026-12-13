#include "layers/multi_scale_deformable_attention.h"

#include <cmath>
#include <cstring>

MultiScaleDeformableAttention::MultiScaleDeformableAttention() {
    one_blob_only = false;
    support_inplace = false;
}

int MultiScaleDeformableAttention::load_param(const ncnn::ParamDict& pd) {
    heads = pd.get(0, 0);
    points = pd.get(1, 0);
    const ncnn::Mat sizes = pd.get(2, ncnn::Mat());
    const int* size = sizes;
    levelSizes.assign(size, size + sizes.w);
    return heads > 0 && points > 0 && !levelSizes.empty() && levelSizes.size() % 2 == 0 ? 0 : -1;
}

int MultiScaleDeformableAttention::forward(const std::vector<ncnn::Mat>& bottoms, std::vector<ncnn::Mat>& tops,
                                           const ncnn::Option& opt) const {
    const ncnn::Mat& values = bottoms[0];
    const ncnn::Mat& locations = bottoms[1];
    const ncnn::Mat& weights = bottoms[2];
    const int channels = values.w;
    const int queries = locations.h;
    const int levels = static_cast<int>(levelSizes.size()) / 2;
    const int headChannels = channels / heads;
    const int headSamples = levels * points;
    if (channels % heads != 0 || locations.w != heads * headSamples * 2 || weights.w != heads * headSamples ||
        weights.h != queries) {
        return -1;
    }
    std::vector<int> levelStart(levels, 0);
    for (int level = 1; level < levels; level++) {
        levelStart[level] = levelStart[level - 1] + levelSizes[2 * (level - 1)] * levelSizes[2 * (level - 1) + 1];
    }
    if (levelStart[levels - 1] + levelSizes[2 * levels - 2] * levelSizes[2 * levels - 1] != values.h) return -1;

    ncnn::Mat out(channels, queries, sizeof(float), opt.blob_allocator);
    if (out.empty()) return -100;

    #pragma omp parallel for num_threads(opt.num_threads)
    for (int query = 0; query < queries; query++) {
        float* sum = out.row(query);
        memset(sum, 0, channels * sizeof(float));
        const float* location = locations.row(query);
        const float* weight = weights.row(query);
        for (int head = 0; head < heads; head++) {
            float* headSum = sum + head * headChannels;
            for (int level = 0; level < levels; level++) {
                const int height = levelSizes[2 * level];
                const int width = levelSizes[2 * level + 1];
                for (int point = 0; point < points; point++) {
                    const int sample = head * headSamples + level * points + point;
                    // grid_sample with align_corners=False: pixel centres sit at half steps.
                    const float x = location[2 * sample] * width - 0.5f;
                    const float y = location[2 * sample + 1] * height - 0.5f;
                    const int left = static_cast<int>(floorf(x));
                    const int top = static_cast<int>(floorf(y));
                    const float right = x - left;
                    const float bottom = y - top;
                    for (int dy = 0; dy < 2; dy++) {
                        const int row = top + dy;
                        if (row < 0 || row >= height) continue;
                        for (int dx = 0; dx < 2; dx++) {
                            const int column = left + dx;
                            if (column < 0 || column >= width) continue;
                            const float share = weight[sample] * (dx ? right : 1 - right) * (dy ? bottom : 1 - bottom);
                            const float* value = values.row(levelStart[level] + row * width + column) +
                                                 head * headChannels;
                            for (int c = 0; c < headChannels; c++) headSum[c] += share * value[c];
                        }
                    }
                }
            }
        }
    }
    tops[0] = out;
    return 0;
}

ncnn::Layer* multiScaleDeformableAttentionCreator(void*) { return new MultiScaleDeformableAttention(); }
