export const TV_PRESET_USER_API_ID = 'user_api_tv_preset_default'
export const TV_PRESET_USER_API_CANDIDATES = [
  {
    id: 'tv_preset_jiexiang',
    name: '杰翔聚合音源',
    author: '杰翔',
    homepage: 'https://gitee.com/yygitee118/jiexiang-Music-Source/raw/main/%E6%9D%B0%E7%BF%94%E9%9F%B3%E4%B9%90%E6%BA%90.js',
    assetPath: 'script/tv-default-user-api-jiexiang.js',
  },
  {
    id: 'tv_preset_juhe',
    name: '聚合API接口 (CF)',
    author: 'lerd',
    homepage: 'https://raw.githubusercontent.com/pdone/lx-music-source/main/juhe/latest.js',
    assetPath: 'script/tv-default-user-api-juhe.js',
  },
  {
    id: 'tv_preset_grass',
    name: '野草',
    author: 'pdone',
    homepage: 'https://cdn.jsdelivr.net/gh/pdone/lx-music-source@main/grass/latest.js',
    assetPath: 'script/tv-default-user-api.js',
  },
] as const
