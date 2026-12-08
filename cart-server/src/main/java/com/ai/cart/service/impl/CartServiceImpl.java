package com.ai.cart.service.impl;

import com.ai.cart.mapper.CartMapper;
import com.ai.cart.pojo.entity.Cart;
import com.ai.cart.service.CartService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class CartServiceImpl extends ServiceImpl<CartMapper, Cart>
    implements CartService {

}




