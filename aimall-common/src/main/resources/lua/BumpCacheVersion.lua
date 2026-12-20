-- KEYS[1] = 水位键 (cacheKey + ':cache:ver')
-- KEYS[2] = 缓存键 (cacheKey)
-- ARGV[1] = 当前毫秒时间戳
-- ARGV[2] = 水位键过期时间(秒)
-- 返回值: 抬升后的水位

local versionKey = KEYS[1]
local cacheKey = KEYS[2]
local nowVersion = tonumber(ARGV[1])
local expire = ARGV[2]

local oldVersion = tonumber(redis.call('get', versionKey) or '0') or 0
local newVersion = (nowVersion > oldVersion) and nowVersion or (oldVersion + 1)

redis.call('setex', versionKey, expire, string.format('%.0f', newVersion))
redis.call('del', cacheKey)

return math.floor(newVersion)