package com.ai.item.service.impl;

import com.ai.item.mapper.ItemMapper;
import com.ai.item.pojo.entity.Item;
import com.ai.item.service.ItemService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class ItemServiceImpl extends ServiceImpl<ItemMapper, Item>
    implements ItemService {

}




