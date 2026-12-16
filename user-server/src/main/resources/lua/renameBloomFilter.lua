local rawData = KEYS[1]
local rawConfig = KEYS[2]
local rebuildData = KEYS[3]
local rebuildConfig = KEYS[4]

local bakData = rawData .. ':bak'

-- rebuildConfig作为“新数据已就绪”的标记，未就绪直接返回
if redis.call('exists', rebuildConfig) == 0 then
    return 0
end

local hasRawData = redis.call('exists', rawData) == 1
local hasRawConfig = redis.call('exists', rawConfig) == 1

-- 备份旧位图；失败直接返回，此时rawData未被改动
if hasRawData then
    local res = redis.pcall('rename', rawData, bakData)
    if type(res) == 'table' and res.err then
        redis.call('unlink', rebuildData)
        redis.call('unlink', rebuildConfig)
        return -1
    end
end

local ok = true

-- 替换位图；rebuildData不存在代表本次预热0条，即空表重建，不报错
if redis.call('exists', rebuildData) == 1 then
    local res = redis.pcall('rename', rebuildData, rawData)
    if type(res) == 'table' and res.err then
        ok = false
    end
end

-- config一致时不动rawConfig；仅当rawConfig缺失时用rebuildConfig兜底补齐
if ok and not hasRawConfig then
    local res = redis.pcall('rename', rebuildConfig, rawConfig)
    if type(res) == 'table' and res.err then
        ok = false
    end
end

-- 失败回滚
if not ok then
    local rolledBack = true

    if hasRawData then
        -- 只按本次hasRawData恢复；恢复失败则保留bakData作为最后一份备份
        local res = redis.pcall('rename', bakData, rawData)
        rolledBack = not (type(res) == 'table' and res.err)
    else
        -- 原本没有rawData，清掉替换过程中可能产生的残留及历史bakData
        redis.call('unlink', rawData)
        redis.call('unlink', bakData)
    end

    -- rawConfig缺失时，用rebuildConfig补齐
    if redis.call('exists', rawConfig) == 0 then
        redis.pcall('rename', rebuildConfig, rawConfig)
    end

    redis.call('unlink', rebuildData)
    if redis.call('exists', rawConfig) == 1 then
        redis.call('unlink', rebuildConfig)
    end

    if not rolledBack then
        return -3
    end
    return -2
end

-- 成功路径：清理备份与临时key
redis.call('unlink', bakData)
redis.call('unlink', rebuildData)
redis.call('unlink', rebuildConfig)
return 1