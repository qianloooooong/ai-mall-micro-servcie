create table `order`(
    id bigint primary key comment '主键ID',
    order_no bigint not null unique comment '订单编号',
    user_id bigint not null comment '用户ID',
    total_price bigint not null comment '订单实际支付金额，单位：分，包含运费',
    freight_amount bigint not null default 0 comment '运费金额，单位：分',
    status tinyint not null comment '订单状态：1-未付款，2-已付款，3-已发货，4-确认收货，5-已评价，6-交易取消，7-已退款',
    create_time datetime not null comment '创建时间',
    pay_time datetime default null comment '支付时间',
    consign_time datetime default null comment '发货时间',
    confirm_time datetime default null comment '确认收货时间',
    comment_time datetime default null comment '评价时间',
    cancel_time datetime default null comment '取消时间',
    refund_time datetime default null comment '退款时间',
    update_time datetime not null comment '更新时间',
    name varchar(64) not null comment '收货人姓名',
    region_name varchar(128) not null default '' comment '省市区全称快照，如“北京市市辖区东城区”，与element-china-area-data v6.1一致',
    address_cipher varbinary(255) not null comment '地址aes-256-gcm密文',
    phone_cipher varbinary(255) not null comment '联系方式aes-256-gcm密文',
    key_version varchar(10) not null default 'v1' comment '加密密钥版本',
    phone_masked varchar(20) not null default '' comment '脱敏展示，如138****8000',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '删除时间',
    index idx_uid_status_time (user_id, status, create_time) comment '用户、状态、创建时间索引'
) engine = innodb, default charset = utf8mb4 comment='订单表';

create table order_status (
    id tinyint primary key comment '订单状态ID',
    status varchar(16) unique not null comment '订单状态'
) engine = innodb, default charset = utf8mb4 comment='订单状态表';
insert into order_status values (1, '未付款'),(2, '已付款'),(3, '已发货'),
                                (4, '已确认收货'),(5, '已评价'),(6, '交易取消'),(7, '已退款');

create table order_item (
    id bigint primary key comment '主键ID',
    order_id bigint not null comment '订单ID',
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
    unique key uk_order_item_sku (order_id, item_sku_id) comment '订单、商品SKU唯一索引'
) engine = innodb, default charset = utf8mb4 comment='订单商品表';

