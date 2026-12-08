package com.ai.trade.service.impl;

import com.ai.trade.mapper.OrderMapper;
import com.ai.trade.pojo.entity.Order;
import com.ai.trade.service.OrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order>
    implements OrderService {

}




