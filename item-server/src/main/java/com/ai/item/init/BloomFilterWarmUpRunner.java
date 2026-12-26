package com.ai.item.init;

import com.ai.common.utils.BloomFilterUtils;
import com.ai.item.pojo.entity.ItemBrand;
import com.ai.item.pojo.entity.Tag;
import com.ai.item.service.ItemBrandService;
import com.ai.item.service.TagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BloomFilterWarmUpRunner implements ApplicationRunner {

    private static final int BATCH_SIZE = 5000;

    private final TagService tagService;

    private final ItemBrandService itemBrandService;

    private final RBloomFilter<String> tagBloomFilter;

    private final RBloomFilter<String> brandBloomFilter;

    private final BloomFilterUtils bloomFilterUtils;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        bloomFilterUtils.warmUp(
                tagBloomFilter,
                "tagBloomFilter",
                lastId -> tagService.lambdaQuery()
                        .gt(Tag::getId, lastId)
                        .orderByAsc(Tag::getId)
                        .last("limit " + BATCH_SIZE)
                        .list(),
                Tag::getId,
                Tag::getName
        );
        bloomFilterUtils.warmUp(
                brandBloomFilter,
                "brandBloomFilter",
                lastId -> itemBrandService.lambdaQuery()
                        .gt(ItemBrand::getId, lastId)
                        .orderByAsc(ItemBrand::getId)
                        .last("limit " + BATCH_SIZE)
                        .list(),
                ItemBrand::getId,
                ItemBrand::getName
        );
    }
}