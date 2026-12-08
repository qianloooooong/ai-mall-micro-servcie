create table item (
    id bigint primary key comment '主键ID',
    item_no bigint not null unique comment '商品编号',
    name varchar(128) not null comment '商品名称',
    description varchar(255) comment '商品描述',
    image varchar(512) comment '商品图片',
    category bigint comment '商品类别',
    brand bigint comment '商品品牌',
    status tinyint not null default 1 comment '商品状态：0-下架，1-正常，2-秒杀商品',
    is_ad tinyint not null default 0 comment '是否广告：0-否，1-是',
    create_time datetime not null comment '创建时间',
    update_time datetime not null comment '更新时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间'
) engine = innodb, default charset = utf8mb4 comment='商品表';

create table item_status (
    id tinyint primary key comment '主键ID',
    status varchar(16) not null comment '商品状态'
) engine = innodb, default charset = utf8mb4 comment='商品状态表';
insert into item_status (id, status) values (0, '下架'),(1, '正常'),(2, '秒杀商品');

create table item_sku (
    id bigint primary key comment '主键ID',
    item_id bigint not null comment '商品ID',
    item_sku_no bigint not null unique comment '商品SKU编号',
    name varchar(128) not null comment '商品SKU名称',
    image varchar(512) comment '商品SKU图片',
    specification varchar(64) not null comment '商品规格，如：500g/袋、30cm×20cm；与quantity共同描述SKU售卖规格和份数',
    quantity int not null comment '规格份数，与specification共同描述SKU售卖规格和份数',
    price bigint not null comment '规格结算总价，单位：分',
    stock int not null default 0 comment '商品SKU库存，按规格份数扣减：购买1份该SKU扣1，与quantity无关',
    create_time datetime not null comment '创建时间',
    update_time datetime not null comment '更新时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间'
) engine = innodb, default charset = utf8mb4 comment='商品SKU表；specification与quantity共同描述SKU售卖规格和份数，如规格500g/袋、份数2，即售卖500g/袋×2，价格100元即该组合总价';

create table item_detail_page_image (
    id bigint primary key comment '主键ID',
    item_id bigint not null comment '商品ID',
    image varchar(512) comment '商品详情图片',
    sort_no int not null default 0 comment '排序编号',
    create_time datetime not null comment '创建时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    index idx_item_id (item_id, sort_no, deleted) comment '索引：商品ID + 排序编号 + 逻辑删除状态'
) engine = innodb, default charset = utf8mb4 comment='商品详情页图片表';

create table item_category (
    id bigint primary key comment '主键ID',
    name varchar(128) not null comment '商品类别名称',
    create_time datetime not null comment '创建时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_name (name, deleted) comment '唯一键：名称 + 逻辑删除状态'
) engine = innodb, default charset = utf8mb4 comment='商品类别表';

create table item_brand (
    id bigint primary key comment '主键ID',
    name varchar(128) not null comment '商品品牌名称',
    create_time datetime not null comment '创建时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_name (name, deleted) comment '唯一键：名称 + 逻辑删除状态'
) engine = innodb, default charset = utf8mb4 comment='商品品牌表';

create table item_comment (
    id bigint primary key comment '主键ID',
    order_id bigint not null comment '订单ID',
    item_id bigint not null comment '商品ID',
    user_id bigint not null comment '用户ID',
    comment varchar(255) not null comment '商品评论',
    rating tinyint not null default 0 comment '评分，1~5，0-未评分',
    create_time datetime not null comment '创建时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_order_id (order_id, item_id, user_id) comment '唯一键：订单ID + 商品ID + 用户ID'
) engine = innodb, default charset = utf8mb4 comment='商品评论表';

create table item_sku_stock_log (
    id bigint primary key comment '主键ID',
    item_id bigint not null comment '商品ID',
    item_sku_id bigint not null comment '商品SKU ID',
    biz_no varchar(64) comment '业务单号',
    request_id varchar(64) unique not null comment '幂等请求ID，全局唯一，一次库存变更一个；由业务方生成并透传，重试必须复用同一ID；格式：{业务类型}:{业务单号}:sku:{itemSkuId}:{动作}，如order:202411230001:sku:1001:deduct',
    change_type tinyint not null comment '变更类型：1-初始化库存，2-入库，3-下单扣减，4-取消回滚，5-人工调整',
    change_num int not null comment '变更数量，正负：初始化/入库为正，下单扣减为负，取消回滚为正，人工调整按实际方向',
    before_stock int not null comment '变更前库存',
    after_stock int not null comment '变更后库存',
    operator_id bigint comment '操作员ID',
    create_time datetime not null comment '创建时间'
) engine = innodb, default charset = utf8mb4 comment='SKU库存流水表';

create table item_sku_stock_change_type (
    id tinyint primary key comment '主键ID',
    change_type varchar(16) not null comment '变更类型',
    operation_code varchar(16) not null comment '变更类型编码'
) engine = innodb, default charset = utf8mb4 comment='SKU库存变更类型表';
insert into item_sku_stock_change_type (id, change_type, operation_code)
values (1, '初始化库存', 'init'),
       (2, '入库', 'inbound'),
       (3, '下单扣减', 'deduct'),
       (4, '取消回滚', 'rollback'),
       (5, '人工调整', 'manual');

create table item_tag (
    id bigint primary key comment '主键ID',
    item_id bigint not null comment '商品ID',
    tag_id bigint not null comment '标签ID',
    create_time datetime not null comment '创建时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_item_tag (item_id, tag_id, deleted) comment '唯一键：商品ID + 标签ID + 逻辑删除状态'
) engine = innodb, default charset = utf8mb4 comment='商品标签表';

create table tag (
    id bigint primary key comment '主键ID',
    name varchar(64) not null comment '标签名称',
    create_time datetime not null comment '创建时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_name (name, deleted) comment '唯一键：名称 + 逻辑删除状态'
) engine = innodb, default charset = utf8mb4 comment='标签表';

create table item_seckill (
    id bigint primary key comment '主键ID',
    item_id bigint not null comment '商品ID',
    seckill_time datetime not null comment '秒杀时间',
    discount_price bigint comment '折扣价格，单位：分',
    discount_rate tinyint comment '折扣率，如：8折为80',
    create_time datetime not null comment '创建时间',
    update_time datetime not null comment '更新时间',
    deleted bigint not null default 0 comment '逻辑删除：0-未删除，id-已删除',
    delete_time datetime default null comment '逻辑删除时间',
    unique key uk_item_id (item_id, seckill_time, deleted) comment '唯一键：商品ID + 秒杀时间 + 逻辑删除状态'
) engine = innodb, default charset = utf8mb4 comment='商品秒杀表';


