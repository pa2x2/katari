#include "layers/custom_layers.h"

#include "layers/multi_scale_deformable_attention.h"
#include "layers/top_k_gather.h"

void registerCustomLayers(ncnn::Net& net) {
    net.register_custom_layer("TopKGather", topKGatherCreator);
    net.register_custom_layer("MultiScaleDeformableAttention", multiScaleDeformableAttentionCreator);
}
