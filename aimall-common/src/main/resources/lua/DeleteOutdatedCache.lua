-- KEYS[1] = 缓存键
-- KEYS[2] = 水位键
-- ARGV[1] = 延迟删除任务记录的删除水位
-- 返回值:
--   0 缓存不存在
--   1 缓存为水位抬升后的新值, 保留
--   2 已删除旧值(或脏数据)
--   3 任务已过时(存在更新的水位)
--   4 水位已过期/不可用, 保守跳过

local cacheKey = KEYS[1]
local versionKey = KEYS[2]
local watermark = tonumber(ARGV[1])

local currentWatermark = tonumber(redis.call('get', versionKey) or '0') or 0

if currentWatermark > watermark then
    return 3
end

if currentWatermark < watermark then
    return 4
end

local payload = redis.call('get', cacheKey)
if not payload then
    return 0
end

local ok, obj = pcall(cjson.decode, payload)
if not ok or type(obj) ~= 'table' or not obj.version then
    redis.call('del', cacheKey)
    return 2
end

local payloadVersion = tonumber(obj.version) or 0
if payloadVersion >= watermark then
    return 1
end

redis.call('del', cacheKey)
return 2