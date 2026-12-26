package com.ai.common.constants;

import java.time.Duration;

public interface RedisConstants {
    String PHONE_CODE = "am:phone:code:";
    String EMAIL_CODE = "am:email:code:";
    Duration CODE_TTL = Duration.ofMinutes(10);
    String PHONE_CODE_LIMITER = "am:phone:code:limit:";
    String EMAIL_CODE_LIMITER = "am:email:code:limit:";
    Duration CODE_LIMITER_TTL = Duration.ofMinutes(1);

    String ID_INCR = "am:id:incr:";
    Duration ID_INCR_TTL = Duration.ofDays(30);

    String USERNAME_BLOOM_FILTER = "{am:user:username:bloom}";
    String MOBILE_BLOOM_FILTER = "{am:user:mobile:bloom}";
    String EMAIL_BLOOM_FILTER = "{am:user:email:bloom}";
    String USERNAME_EXISTED = "am:user:username:exist:";
    Duration USERNAME_EXISTED_TTL = Duration.ofMinutes(1);
    String PHONE_EXISTED = "am:user:mobile:exist:";
    Duration PHONE_EXISTED_TTL = Duration.ofMinutes(1);
    String EMAIL_EXISTED = "am:user:email:exist:";
    Duration EMAIL_EXISTED_TTL = Duration.ofMinutes(1);

    String TAG_BLOOM_FILTER = "{am:item:tag:bloom}";
    String BRAND_BLOOM_FILTER = "{am:item:brand:bloom}";
    String TAG_EXISTED = "am:item:tag:exist:";
    Duration TAG_EXISTED_TTL = Duration.ofMinutes(1);
    String BRAND_EXISTED = "am:item:brand:exist:";
    Duration BRAND_EXISTED_TTL = Duration.ofMinutes(1);

    Duration NULL_DATA_EXPIRE = Duration.ofSeconds(30L);

    String LOCK_PREFIX = "lock:";

    String USER_ADDRESS = "am:user:addr:";
    Duration USER_ADDR_TTL = Duration.ofMinutes(30);
    String USER_INFO = "am:user:info:";
    Duration USER_INFO_TTL = Duration.ofMinutes(30);

    String REBUILD_SUFFIX = ":rebuild";

    String CACHE_VERSION_SUFFIX = ":cache:ver";
    Duration CACHE_VERSION_TTL = Duration.ofMinutes(30);

    String ITEM_CATEGORY_LIST = "am:item:category:list";
    Duration ITEM_CATEGORY_LIST_TTL = Duration.ofMinutes(30);
    String ITEM_CATEGORY = "am:item:category:";
    Duration ITEM_CATEGORY_TTL = Duration.ofMinutes(30);
    String ITEM_BRAND = "am:item:brand:";
    Duration ITEM_BRAND_TTL = Duration.ofMinutes(30);
}
