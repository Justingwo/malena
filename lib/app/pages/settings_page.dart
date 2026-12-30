import 'dart:math';

import 'package:auto_route/auto_route.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:subtracks/l10n/app_localizations.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:path/path.dart' as p;
import 'package:share_plus/share_plus.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../log.dart';
import '../../models/support.dart';
import '../../models/settings.dart';
import '../../services/lyrics_service.dart';
import '../../services/settings_service.dart';
import '../../state/init.dart';
import '../app_router.dart';
import '../bottom_inset.dart';
import '../dialogs.dart';
import '../../state/theme.dart';

const kHorizontalPadding = 16.0;

@RoutePage()
class SettingsPage extends HookConsumerWidget {
  const SettingsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final activeSource = ref
        .watch(settingsServiceProvider.select((value) => value.activeSource));
    return Scaffold(
      appBar: AppBar(
        title: Text(l.navigationTabsSettings),
      ),
      body: ListView(
        // 默认 padding 会吃 MediaQuery 底部悬浮层高度，与末尾
        // BottomOverlaySpacer 双份。清零，只留 spacer 一份。
        padding: EdgeInsets.zero,
        children: [
          _SectionHeader(l.settingsServersName),
          const _Sources(),
          _SectionHeader(l.settingsNetworkName),
          const _Network(),
          _SectionHeader(l.settingsPersonalizationName),
          const _Section(children: [_ThemeSelector(), _LyricsSource()]),
          _SectionHeader(l.settingsAboutName),
          _About(),
          if (activeSource != null) ...[
            const SizedBox(height: 32),
            const _LogoutButton(),
          ],
          const BottomOverlaySpacer(),
        ],
      ),
    );
  }
}

// ✨ 重构：扁平化区块，并在结尾直接跟一个分割线
class _Section extends StatelessWidget {
  final List<Widget> children;

  const _Section({required this.children});

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        ...children,
        const SizedBox(height: 8),
        // ✨ 一个部分完了直接一个横贯的分割线
        Divider(
            height: 1,
            thickness: 1,
            color: theme.colorScheme.outlineVariant.withOpacity(0.4)),
      ],
    );
  }
}

// ✨ 重构：调整边距，使标题贴合左侧边界
class _SectionHeader extends StatelessWidget {
  final String title;

  const _SectionHeader(this.title);

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);

    return Padding(
      // 左侧对齐列表项的图标
      padding: const EdgeInsets.only(left: 16, right: 16, top: 16, bottom: 8),
      child: Text(
        title,
        style: theme.textTheme.titleSmall?.copyWith(
          color: theme.colorScheme.primary, // 保持主题强调色
          fontWeight: FontWeight.bold,
        ),
      ),
    );
  }
}

class _Network extends StatelessWidget {
  const _Network();

  @override
  Widget build(BuildContext context) {
    return const _Section(
      children: [
        _MaxBitrateWifi(),
        _MaxBitrateMobile(),
        _StreamFormat(),
      ],
    );
  }
}

class _About extends HookConsumerWidget {
  _About();

  final _homepage = Uri.parse('https://github.com/Justingwo/malena');
  static const _donateAddress =
      '0x29740029786C508627b083e6fc0B48AFE9bd6C76';

  Widget _coinBadge(String symbol, String name, Color color) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 40,
          height: 40,
          decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          alignment: Alignment.center,
          child: Text(
            symbol,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 18,
              fontWeight: FontWeight.bold,
            ),
          ),
        ),
        const SizedBox(height: 4),
        Text(name, style: const TextStyle(fontSize: 11)),
      ],
    );
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final pkg = ref.watch(packageInfoProvider).requireValue;
    final theme = Theme.of(context);

    return _Section(
      children: [
        ListTile(
          leading: const Icon(Icons.info_outline_rounded),
          title: const Text('Malena'),
          trailing: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                l.settingsAboutVersion(pkg.version),
                style: TextStyle(color: theme.colorScheme.onSurfaceVariant),
              ),
              const SizedBox(width: 4),
              const Icon(Icons.chevron_right_rounded,
                  size: 20, color: Colors.grey),
            ],
          ),
        ),
        ListTile(
          leading: const Icon(Icons.gavel_rounded),
          title: Text(l.settingsAboutActionsLicenses),
          trailing: const Icon(Icons.chevron_right_rounded,
              size: 20, color: Colors.grey),
          onTap: () => showLicensePage(
            context: context,
            applicationName: 'Malena',
            applicationVersion: pkg.version,
            applicationLegalese:
                'Malena is free software licensed under the GNU General '
                'Public License v3.0. Based on Subtracks.',
          ),
        ),
        ListTile(
          leading: const Icon(Icons.home_rounded),
          title: Text(l.settingsAboutActionsProjectHomepage),
          trailing: const Icon(Icons.open_in_new_rounded,
              size: 20, color: Colors.grey),
          onTap: () =>
              launchUrl(_homepage, mode: LaunchMode.externalApplication),
        ),
        ListTile(
          leading: const Icon(Icons.favorite_outline_rounded),
          title: Text(l.settingsAboutActionsSupport),
          trailing: const Icon(Icons.chevron_right_rounded,
              size: 20, color: Colors.grey),
          onTap: () => showDialog<void>(
            context: context,
            builder: (context) => AlertDialog(
              title: const Text('支持开发者'),
              content: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'Malena 是自由软件。如果它陪你听过好歌，'
                    '欢迎用加密货币支持开发者继续维护。',
                  ),
                  const SizedBox(height: 16),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      _coinBadge('Ξ', 'ETH', const Color(0xFF627EEA)),
                      _coinBadge('₮', 'USDT', const Color(0xFF26A17B)),
                      _coinBadge('\$', 'USDC', const Color(0xFF2775CA)),
                      _coinBadge('B', 'BNB', const Color(0xFFF0B90B)),
                      _coinBadge('P', 'POL', const Color(0xFF8247E5)),
                    ],
                  ),
                  const SizedBox(height: 16),
                  const SelectableText(
                    _donateAddress,
                    style: TextStyle(fontFamily: 'monospace', fontSize: 13),
                  ),
                  const SizedBox(height: 8),
                  const Text('EVM 地址（以太坊及兼容链）'),
                ],
              ),
              actions: [
                TextButton(
                  onPressed: () => Navigator.of(context).pop(),
                  child: const Text('关闭'),
                ),
                FilledButton.icon(
                  icon: const Icon(Icons.copy_rounded, size: 18),
                  label: const Text('复制地址'),
                  onPressed: () async {
                    final messenger = ScaffoldMessenger.of(context);
                    final navigator = Navigator.of(context);
                    await Clipboard.setData(
                      const ClipboardData(text: _donateAddress),
                    );
                    navigator.pop();
                    messenger.showSnackBar(
                      const SnackBar(content: Text('捐赠地址已复制')),
                    );
                  },
                ),
              ],
            ),
          ),
        ),
        ListTile(
          leading: const Icon(Icons.share_rounded),
          title: Text(l.settingsAboutShareLogs),
          trailing: const Icon(Icons.chevron_right_rounded,
              size: 20, color: Colors.grey),
          onTap: () async {
            final files = await logFiles();
            if (files.isEmpty) return;

            final value = await showDialog<String>(
              context: context,
              builder: (context) => MultipleChoiceDialog<String>(
                title: l.settingsAboutChooseLog,
                current: files.first.path,
                options: files
                    .map((e) => MultiChoiceOption.string(
                          title: p.basename(e.path),
                          option: e.path,
                        ))
                    .toIList(),
              ),
            );

            if (value == null) return;
            Share.shareXFiles(
              [XFile(value, mimeType: 'text/plain')],
              subject: 'Logs from subtracks: ${String.fromCharCodes(
                List.generate(8, (_) => Random().nextInt(26) + 65),
              )}',
            );
          },
        ),
      ],
    );
  }
}

class _MaxBitrateWifi extends HookConsumerWidget {
  const _MaxBitrateWifi();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final bitrate = ref.watch(settingsServiceProvider.select(
      (value) => value.app.maxBitrateWifi,
    ));
    final l = AppLocalizations.of(context);

    return _MaxBitrateOption(
      title: l.settingsNetworkOptionsMaxBitrateWifiTitle,
      bitrate: bitrate,
      icon: Icons.wifi_rounded,
      onChange: (value) {
        ref.read(settingsServiceProvider.notifier).setMaxBitrateWifi(value);
      },
    );
  }
}

class _MaxBitrateMobile extends HookConsumerWidget {
  const _MaxBitrateMobile();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final bitrate = ref.watch(settingsServiceProvider.select(
      (value) => value.app.maxBitrateMobile,
    ));
    final l = AppLocalizations.of(context);

    return _MaxBitrateOption(
      title: l.settingsNetworkOptionsMaxBitrateMobileTitle,
      bitrate: bitrate,
      icon: Icons.cell_tower_rounded,
      onChange: (value) {
        ref.read(settingsServiceProvider.notifier).setMaxBitrateMobile(value);
      },
    );
  }
}

class _MaxBitrateOption extends HookConsumerWidget {
  final String title;
  final int bitrate;
  final IconData icon;
  final void Function(int value) onChange;

  const _MaxBitrateOption({
    required this.title,
    required this.bitrate,
    required this.icon,
    required this.onChange,
  });

  static const options = [0, 24, 32, 64, 96, 128, 192, 256, 320];

  String _bitrateText(AppLocalizations l, int bitrate) {
    return bitrate == 0
        ? l.settingsNetworkValuesUnlimitedKbps
        : l.settingsNetworkValuesKbps(bitrate.toString());
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final theme = Theme.of(context);

    return ListTile(
      leading: Icon(icon),
      title: Text(title),
      trailing: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            _bitrateText(l, bitrate),
            style: TextStyle(
                color: theme.colorScheme.onSurfaceVariant, fontSize: 14),
          ),
          const SizedBox(width: 4),
          const Icon(Icons.unfold_more_rounded, size: 20, color: Colors.grey),
        ],
      ),
      onTap: () async {
        final value = await showDialog<int>(
          context: context,
          builder: (context) => MultipleChoiceDialog<int>(
            title: title,
            current: bitrate,
            options: options
                .map((opt) => MultiChoiceOption.int(
                      title: _bitrateText(l, opt),
                      option: opt,
                    ))
                .toIList(),
          ),
        );

        if (value != null) {
          onChange(value);
        }
      },
    );
  }
}

class _StreamFormat extends HookConsumerWidget {
  const _StreamFormat();

  static const options = ['', 'mp3', 'opus', 'ogg'];

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final streamFormat = ref.watch(
      settingsServiceProvider.select((value) => value.app.streamFormat),
    );
    final l = AppLocalizations.of(context);
    final theme = Theme.of(context);

    return ListTile(
      leading: const Icon(Icons.audio_file_outlined),
      title: Text(l.settingsNetworkOptionsStreamFormat),
      trailing: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            streamFormat ?? l.settingsNetworkOptionsStreamFormatServerDefault,
            style: TextStyle(
                color: theme.colorScheme.onSurfaceVariant, fontSize: 14),
          ),
          const SizedBox(width: 4),
          const Icon(Icons.unfold_more_rounded, size: 20, color: Colors.grey),
        ],
      ),
      onTap: () async {
        final value = await showDialog<String>(
          context: context,
          builder: (context) => MultipleChoiceDialog<String>(
            title: l.settingsNetworkOptionsStreamFormat,
            current: streamFormat ?? '',
            options: options
                .map((opt) => MultiChoiceOption.string(
                      title: opt == ''
                          ? l.settingsNetworkOptionsStreamFormatServerDefault
                          : opt,
                      option: opt,
                    ))
                .toIList(),
          ),
        );

        if (value != null) {
          ref
              .read(settingsServiceProvider.notifier)
              .setStreamFormat(value == '' ? null : value);
        }
      },
    );
  }
}

class _ThemeSelector extends HookConsumerWidget {
  const _ThemeSelector();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final currentTheme = ref.watch(themeModeProvider);
    final theme = Theme.of(context);

    // ✨ 修复 1：必须先获取多语言实例，下面才能调用 l.xxx
    final l = AppLocalizations.of(context);

    String getThemeName(AppThemeMode mode) {
      switch (mode) {
        case AppThemeMode.material3:
          return l.settingsThemeMaterial3;
        case AppThemeMode.apple:
          return l.settingsThemeApple;
        case AppThemeMode.spotify:
          return l.settingsThemeSpotify;
        default:
          return l.settingsThemeUnknown;
      }
    }

    return ListTile(
      leading: const Icon(Icons.palette_outlined),
      // ✨ 修复 2：因为使用了变量 l，所以这里绝对不能加 const
      title: Text(l.settingsThemeTitle),
      trailing: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            getThemeName(currentTheme),
            style: TextStyle(
                color: theme.colorScheme.onSurfaceVariant, fontSize: 14),
          ),
          const SizedBox(width: 4),
          const Icon(Icons.unfold_more_rounded, size: 20, color: Colors.grey),
        ],
      ),
      onTap: () async {
        final value = await showDialog<String>(
          context: context,
          builder: (context) => MultipleChoiceDialog<String>(
            // ✨ 修复 3：去掉 text()，直接传入字符串
            title: l.settingsThemeDialogTitle,
            current: currentTheme.name,
            options: AppThemeMode.values
                .map((opt) => MultiChoiceOption.string(
                      title: getThemeName(opt),
                      option: opt.name,
                    ))
                .toIList(),
          ),
        );

        if (value != null) {
          ref.read(themeModeProvider.notifier).state =
              AppThemeMode.values.byName(value);
        }
      },
    );
  }
}

class _Sources extends HookConsumerWidget {
  const _Sources();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final sources = ref.watch(settingsServiceProvider.select(
      (value) => value.sources,
    ));

    final l = AppLocalizations.of(context);

    return _Section(
      children: [
        for (var source in sources)
          ListTile(
            leading: const Icon(Icons.storage_rounded),
            // 只显示服务器地址，不显示名称；单账号不需要
            // 后面的选中圆点（Radio）。
            title: Text(
              source.address.toString(),
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
            trailing: IconButton(
              icon: const Icon(Icons.info_outline_rounded,
                  size: 20, color: Colors.grey),
              onPressed: () {
                // 强制转换为 SubsonicSettings 强类型以提取局域网扩展字段
                if (source is SubsonicSettings) {
                  _showServerInfoBottomSheet(context, source);
                }
              },
            ),
            onTap: () => ref
                .read(settingsServiceProvider.notifier)
                .setActiveSource(source.id),
          ),
        if (sources.isEmpty)
          ListTile(
            leading: const Icon(Icons.add_circle_outline_rounded),
            title: Text(l.settingsServersActionsAdd),
            trailing: const Icon(Icons.chevron_right_rounded,
                size: 20, color: Colors.grey),
            onTap: () {
              context.pushRoute(SourceRoute());
            },
          ),
        if (kDebugMode)
          ListTile(
            leading: const Icon(Icons.bug_report_rounded),
            title: const Text('Add TEST'),
            trailing: const Icon(Icons.chevron_right_rounded,
                size: 20, color: Colors.grey),
            onTap: () {
              ref.read(settingsServiceProvider.notifier).addTestSource('TEST');
            },
          ),
      ],
    );
  }
}

class _LogoutButton extends HookConsumerWidget {
  const _LogoutButton();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final l = AppLocalizations.of(context); // 获取多语言实例
    final activeSource = ref.watch(settingsServiceProvider.select(
      (value) => value.activeSource,
    ));

    // 没有登录账号时不显示退出按钮
    if (activeSource == null) return const SizedBox.shrink();

    return Center(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16),
        child: OutlinedButton.icon(
          style: OutlinedButton.styleFrom(
            side: BorderSide(color: theme.colorScheme.primary, width: 1.5),
            foregroundColor: theme.colorScheme.primary,
            padding: const EdgeInsets.symmetric(horizontal: 32, vertical: 12),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(100),
            ),
          ),
          icon: const Icon(Icons.logout_rounded, size: 20),
          // 1. 主按钮文本：对应的 l10n key[cite: 1]
          label: Text(
            l.settingsServersActionsLogout,
            style: const TextStyle(fontSize: 15, fontWeight: FontWeight.bold),
          ),
          onPressed: () async {
            final confirm = await showDialog<bool>(
              context: context,
              builder: (context) => AlertDialog(
                // 2. 弹窗标题[cite: 1]
                title: Text(l.settingsServersActionsLogout),
                // 3. 弹窗内容提示[cite: 1]
                content: Text(l.settingsServersDialogDisconnectConfirm),
                actions: [
                  TextButton(
                    onPressed: () => Navigator.of(context).pop(false),
                    // 4. 通用取消[cite: 1]
                    child: Text(l.dialogActionsCancel),
                  ),
                  TextButton(
                    onPressed: () => Navigator.of(context).pop(true),
                    // 5. 通用确认[cite: 1]
                    child: Text(
                      l.dialogActionsConfirm,
                      style: TextStyle(color: theme.colorScheme.primary),
                    ),
                  ),
                ],
              ),
            );

            if (confirm == true) {
              // 真正退出：删除当前账号（含凭据与下载），回到未登录状态
              await ref
                  .read(settingsServiceProvider.notifier)
                  .deleteSource(activeSource.id);
            }
          },
        ),
      ),
    );
  }
}

void _showServerInfoBottomSheet(BuildContext context, SubsonicSettings source) {
  final theme = Theme.of(context);
  final l = AppLocalizations.of(context); // 完美调用多语言实例

  // 逻辑清洗与国际化语言绑定
  String modeText = l.serverInfoModePublic;
  String finalAddress = source.address.toString();

  if (source.lanAddress != null && source.lanAddress!.isNotEmpty) {
    if (source.address.toString().contains(source.lanAddress!)) {
      modeText = l.serverInfoModeLan;
      finalAddress = '${source.lanAddress}:${source.lanPort ?? "4533"}';
    } else {
      modeText = l.serverInfoModeHybrid;
    }
  }

  showModalBottomSheet(
    context: context,
    useSafeArea: true,
    isScrollControlled: true,
    backgroundColor: theme.colorScheme.surface,
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
    ),
    builder: (context) {
      return Padding(
        padding: const EdgeInsets.fromLTRB(24, 12, 24, 32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: Container(
                width: 40,
                height: 4,
                decoration: BoxDecoration(
                  color: theme.colorScheme.onSurfaceVariant.withOpacity(0.4),
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            const SizedBox(height: 24),
            Text(
              l.serverInfoTitle, // 动态多语言：服务器信息
              style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold),
              textAlign: TextAlign.center,
            ),
            const SizedBox(height: 24),
            
            // 1. 连接模式条目
            _InfoTile(label: l.serverInfoConnectionMode, value: modeText, icon: Icons.lan_rounded),
            
            // 2. 动态主地址条目
            _InfoTile(label: l.serverInfoAddress, value: finalAddress, icon: Icons.cloud_queue_rounded),
            
            // 3. 局域网专属地址条目
            if (modeText == l.serverInfoModeHybrid)
              _InfoTile(
                label: l.serverInfoLanAddress, 
                value: '${source.lanAddress}:${source.lanPort ?? "4533"}', 
                icon: Icons.router_rounded
              ),
              
            // 4. 用户名条目
            _InfoTile(label: l.serverInfoUsername, value: source.username, icon: Icons.person_outline_rounded),
            
            const SizedBox(height: 16),
          ],
        ),
      );
    },
  );
}

class _InfoTile extends StatelessWidget {
  final String label;
  final String value;
  final IconData icon;

  const _InfoTile({
    required this.label, 
    required this.value, 
    required this.icon,
  });

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 8),
      child: Container(
        decoration: BoxDecoration(
          color: theme.colorScheme.surfaceContainerHighest.withOpacity(0.3),
          borderRadius: BorderRadius.circular(12),
        ),
        child: ListTile(
          leading: Icon(icon, color: theme.colorScheme.primary),
          title: Text(
            label,
            style: theme.textTheme.bodySmall?.copyWith(
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
          subtitle: Padding(
            padding: const EdgeInsets.only(top: 4),
            child: Text(
              value,
              style: theme.textTheme.bodyLarge?.copyWith(
                fontWeight: FontWeight.w500,
              ),
            ),
          ),
        ),
      ),
    );
  }
}
class _LyricsSource extends HookConsumerWidget {
  const _LyricsSource();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final source = ref.watch(lyricsSourceProvider);
    final theme = Theme.of(context);

    return ListTile(
      leading: const Icon(Icons.mic_none_rounded),
      title: const Text('歌词源'),
      trailing: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            source.label,
            style: TextStyle(
                color: theme.colorScheme.onSurfaceVariant, fontSize: 14),
          ),
          const SizedBox(width: 4),
          const Icon(Icons.unfold_more_rounded, size: 20, color: Colors.grey),
        ],
      ),
      onTap: () async {
        final value = await showDialog<String>(
          context: context,
          builder: (context) => MultipleChoiceDialog<String>(
            title: '歌词源',
            current: source.name,
            options: LyricsSource.values
                .map((opt) => MultiChoiceOption.string(
                      title: opt.label,
                      option: opt.name,
                    ))
                .toIList(),
          ),
        );

        if (value != null) {
          ref.read(lyricsSourceProvider.notifier).setSource(
                LyricsSource.values.firstWhere((e) => e.name == value),
              );
        }
      },
    );
  }
}
