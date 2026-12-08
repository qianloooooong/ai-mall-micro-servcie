package com.ai.trade.service.impl;

import com.ai.trade.mapper.OrderStatusMapper;
import com.ai.trade.pojo.entity.OrderStatus;
import com.ai.trade.service.OrderStatusService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class OrderStatusServiceImpl extends ServiceImpl<OrderStatusMapper, OrderStatus>
    implements OrderStatusService {

}




