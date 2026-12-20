-- KEYS[1] = 缓存键
-- KEYS[2] = 水位键
-- ARGV[1] = 期望水位值
-- ARGV[2] = 缓存信封 JSON
-- ARGV[3] = 过期时间
-- 返回值: 1-写入成功; 0-水位已变化, 放弃写入

local cacheKey = KEYS[1]
local versionKey = KEYS[2]
local expectedVersion = tonumber(ARGV[1])
local cacheEnvelope = ARGV[2]
local expire = ARGV[3]

local currentVersion = tonumber(redis.call('get', versionKey) or '0') or 0
if currentVersion ~= expectedVersion then
    return 0
end

redis.call('setex', cacheKey, expire, cacheEnvelope)
return 1
