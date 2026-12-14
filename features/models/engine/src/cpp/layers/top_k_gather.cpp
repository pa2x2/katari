#include "layers/top_k_gather.h"

#include <algorithm>
#include <cstring>
#include <numeric>

TopKGather::TopKGather() {
    one_blob_only = false;
    support_inplace = false;
}

int TopKGather::load_param(const ncnn::ParamDict& pd) {
    k = pd.get(0, 0);
    return k > 0 ? 0 : -1;
}

int TopKGather::forward(const std::vector<ncnn::Mat>& bottoms, std::vector<ncnn::Mat>& tops,
                        const ncnn::Option& opt) const {
    const ncnn::Mat& scores = bottoms[0];
    const int anchors = static_cast<int>(scores.total());
    if (anchors < k) return -1;
    std::vector<int> order(anchors);
    std::iota(order.begin(), order.end(), 0);
    const float* score = scores;
    // Ties keep the lower index first, as torch.topk does.
    std::partial_sort(order.begin(), order.begin() + k, order.end(), [score](int a, int b) {
        return score[a] > score[b] || (score[a] == score[b] && a < b);
    });
    for (size_t t = 0; t < tops.size(); t++) {
        const ncnn::Mat& rows = bottoms[t + 1];
        if (rows.h != anchors) return -1;
        ncnn::Mat chosen(rows.w, k, rows.elemsize, opt.blob_allocator);
        if (chosen.empty()) return -100;
        for (int i = 0; i < k; i++) {
            memcpy(chosen.row<char>(i), rows.row<const char>(order[i]), rows.w * rows.elemsize);
        }
        tops[t] = chosen;
    }
    return 0;
}

ncnn::Layer* topKGatherCreator(void*) { return new TopKGather(); }
