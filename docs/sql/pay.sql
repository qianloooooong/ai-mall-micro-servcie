create table pay_billing (
    id bigint primary key comment '主键ID',
    pay_billing_no bigint not null unique comment '支付订单编号',
    order_id bigint not null comment '订单ID',
    user_id bigint not null comment '用户ID',
    payment_type tinyint not null comment '支付类型：1-余额支付，2-微信支付，3-支付宝支付',
    amount bigint not null comment '支付金额，单位：分',
    expand_json json default null comment '拓展字段，用于传递不同渠道单独处理的字段',
    result_code varchar(32) default '' comment '第三方返回业务码',
    result_msg varchar(255) default '' comment '第三方返回提示信息',
    status tinyint not null comment '支付状态：0-待提交，1-待支付，2-支付成功，3-支付取消，4-支付超时，5-支付失败',
    create_time datetime not null comment '创建时间',
    pay_success_time datetime default null comment '支付成功时间',
    pay_expire_time datetime default null comment '支付截止时间',
    pay_cancel_time datetime default null comment '支付取消时间',
    update_time datetime not null comment '更新时间'
) engine = innodb, default charset = utf8mb4 comment='支付账单表';

create table pay_billing_payment_type (
    id tinyint primary key comment '支付类型ID',
    payment_type varchar(16) unique not null comment '支付类型'
) engine = innodb, default charset = utf8mb4 comment='支付类型表';
insert into pay_billing_payment_type values (1, '余额支付'),(2, '微信支付'),(3, '支付宝支付');

create table pay_billing_status (
    id tinyint primary key comment '支付状态ID',
    status varchar(16) unique not null comment '支付状态'
) engine = innodb, default charset = utf8mb4 comment='支付状态表';
insert into pay_billing_status values (0, '待提交'),(1, '待支付'),(2, '支付成功'),(3, '支付取消'),
                                      (4, '支付超时'),(5, '支付失败');

create table refund_billing (
    id bigint primary key comment '主键ID',
    refund_billing_no bigint not null unique comment '退款订单编号',
    order_id bigint unique not null comment '订单ID',
    user_id bigint not null comment '用户ID',
    pay_billing_id bigint not null comment '支付订单ID',
    refund_type tinyint not null comment '退款类型：1-余额退款，2-微信退款，3-支付宝退款',
    amount bigint not null comment '退款金额，单位：分',
    expand_json json default null comment '拓展字段，用于传递不同渠道单独处理的字段',
    result_code varchar(32) default '' comment '第三方返回业务码',
    result_msg varchar(255) default '' comment '第三方返回提示信息',
    status tinyint not null comment '退款状态：0-待提交，1-待退款，2-退款成功，3-退款失败',
    create_time datetime not null comment '创建时间',
    refund_success_time datetime default null comment '退款成功时间',
    refund_fail_time datetime default null comment '退款失败时间',
    update_time datetime not null comment '更新时间'
) engine = innodb, default charset = utf8mb4 comment='退款账单表';

create table refund_billing_refund_type (
    id tinyint primary key comment '退款类型ID',
    refund_type varchar(16) unique not null comment '退款类型'
) engine = innodb, default charset = utf8mb4 comment='退款类型表';
insert into refund_billing_refund_type values (1, '余额退款'),(2, '微信退款'),(3, '支付宝退款');

create table refund_billing_status (
    id tinyint primary key comment '退款状态ID',
    status varchar(16) unique not null comment '退款状态'
) engine = innodb, default charset = utf8mb4 comment='退款状态表';
insert into refund_billing_status values (0, '待提交'),(1, '待退款'),(2, '退款成功'),(3, '退款失败');


