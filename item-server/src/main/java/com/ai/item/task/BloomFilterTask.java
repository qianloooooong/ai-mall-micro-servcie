package com.ai.item.task;

import com.ai.common.utils.BloomFilterUtils;
import com.ai.item.pojo.entity.ItemBrand;
import com.ai.item.pojo.entity.Tag;
import com.ai.item.service.ItemBrandService;
import com.ai.item.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import static com.ai.common.constants.RedisConstants.BRAND_BLOOM_FILTER;
import static com.ai.common.constants.RedisConstants.TAG_BLOOM_FILTER;
import static com.ai.common.utils.BloomFilterUtils.BATCH_SIZE;
import static com.ai.item.config.BloomFilterConfig.CAPACITY;
import static com.ai.item.config.BloomFilterConfig.FALSE_PROBABILITY;

@Component
@RequiredArgsConstructor
public class BloomFilterTask {

    private final BloomFilterUtils bloomFilterUtils;

    private final TagService tagService;

    private final ItemBrandService itemBrandService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void rebuildBrandBloomFilter() {
        String brandBloomFilterName = "brandBloomFilterName";
        bloomFilterUtils.rebuild(
                BRAND_BLOOM_FILTER,
                rebuildFilter -> bloomFilterUtils.warmUp(
                        rebuildFilter,
                        brandBloomFilterName,
                        lastId -> itemBrandService.lambdaQuery()
                                .gt(ItemBrand::getId, lastId)
                                .orderByAsc(ItemBrand::getId)
                                .last("limit " + BATCH_SIZE)
                                .list(),
                        ItemBrand::getId,
                        ItemBrand::getName
                ),
                brandBloomFilterName,
                CAPACITY, FALSE_PROBABILITY
        );
    }

    @Scheduled(cron = "0 5 3 * * ?")
    public void rebuildTagBloomFilter() {
        String tagBloomFilterName = "tagBloomFilterName";
        bloomFilterUtils.rebuild(
                TAG_BLOOM_FILTER,
                rebuildFilter -> bloomFilterUtils.warmUp(
                        rebuildFilter,
                        tagBloomFilterName,
                        lastId -> tagService.lambdaQuery()
                                .gt(Tag::getId, lastId)
                                .orderByAsc(Tag::getId)
                                .last("limit " + BATCH_SIZE)
                                .list(),
                        Tag::getId,
                        Tag::getName
                ),
                tagBloomFilterName,
                CAPACITY,
                FALSE_PROBABILITY
        );
    }
}
