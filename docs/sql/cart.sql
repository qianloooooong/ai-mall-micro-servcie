create table cart (
    id bigint primary key comment '主键ID',
    user_id bigint not null comment '用户ID',
    item_id bigint not null comment '商品ID',
    item_sku_id bigint not null comment '商品SKU ID',
    item_name varchar(128) not null comment '商品名称',
    sku_image varchar(512) not null comment '商品图片',
    sku_name varchar(128) not null comment '商品SKU名称',
    sku_price bigint not null comment '商品价格，单位：分',
    sku_discount_amount bigint not null default 0 comment '商品折扣价格，单位：分',
    sku_specification varchar(255) not null comment '商品规格',
    sku_quantity int not null comment '规格份数',
    number int not null comment '商品数量，限制小于等于999',
    create_time datetime not null comment '创建时间',
    update_time datetime not null comment '更新时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_user_id_item_sku_id_deleted (user_id, item_sku_id, deleted) comment '用户、商品SKU、逻辑删除唯一索引'
) engine = innodb, default charset = utf8mb4 comment='购物车表';

