# Subtracks UI 文件结构参考

项目路径：`lib/app/`

## 全局外观 / 主题

| 文件 | 作用 |
|---|---|
| `app.dart` | 顶层 App 组件，`MaterialApp` / `ThemeData` 全局主题配置（配色、字体等大概率在这） |
| `gradient.dart` | 渐变色效果定义 |
| `buttons.dart` | 全局通用按钮样式 |
| `lists.dart` | 列表项的通用样式 / 布局 |
| `items.dart` | 通用条目组件（如歌曲 / 专辑卡片样式） |
| `images.dart` | 图片资源相关 |

## 具体页面（`lib/app/pages/`）

| 文件 | 对应界面 |
|---|---|
| `bottom_nav_page.dart` | 底部导航栏整体框架 |
| `library_page.dart` | 音乐库主页 |
| `library_albums_page.dart` | 音乐库 - 专辑分类 |
| `library_artists_page.dart` | 音乐库 - 艺术家分类 |
| `library_songs_page.dart` | 音乐库 - 歌曲分类 |
| `library_playlists_page.dart` | 音乐库 - 播放列表分类 |
| `browse_page.dart` | 浏览页 |
| `search_page.dart` | 搜索页 |
| `artist_page.dart` | 艺术家详情页 |
| `songs_page.dart` | 歌曲列表页 |
| `now_playing_page.dart` | 正在播放全屏页 |
| `now_playing_bar.dart` | 底部常驻迷你播放条 |
| `settings_page.dart` | 设置页 |
| `source_page.dart` | 音源 / 服务器配置页 |

## 弹窗 / 交互组件

| 文件 | 作用 |
|---|---|
| `dialogs.dart` | 各类对话框 |
| `context_menus.dart` | 右键 / 长按菜单 |
| `snackbars.dart` | 底部提示条 |

## Hooks（`lib/app/hooks/`）

| 文件 | 作用 |
|---|---|
| `use_download_actions.dart` | 下载相关逻辑 hook |
| `use_list_query_paging_controller.dart` | 列表分页查询 hook |
| `use_paging_controller.dart` | 通用分页控制 hook |

## ⚠️ 不要手动编辑

所有 `.g.dart` 结尾的文件都是代码生成器自动产出的，手动修改会在下次跑 `build_runner` 时被覆盖：

- `app.g.dart`
- `app_router.gr.dart`
- `bottom_nav_page.g.dart`
- `browse_page.g.dart`
- `library_page.g.dart`
- `search_page.g.dart`
- `library_songs_page.g.dart`
- `images.g.dart`

要改的是它们对应的**不带 `.g.`** 的源文件（比如改 `app.dart`，而不是 `app.g.dart`）。

## 不属于 UI 的目录（业务逻辑 / 数据层，无需在此找布局代码）

- `lib/cache/`
- `lib/database/`
- `lib/http/`
- `lib/models/`
- `lib/services/`
- `lib/sources/`
- `lib/state/`
- `lib/l10n/`（多语言文本）
