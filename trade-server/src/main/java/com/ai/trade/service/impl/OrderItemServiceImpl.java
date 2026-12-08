package com.ai.trade.service.impl;

import com.ai.trade.mapper.OrderItemMapper;
import com.ai.trade.pojo.entity.OrderItem;
import com.ai.trade.service.OrderItemService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class OrderItemServiceImpl extends ServiceImpl<OrderItemMapper, OrderItem>
    implements OrderItemService {

}




