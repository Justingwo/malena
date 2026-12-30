import 'package:auto_route/auto_route.dart';
import 'package:collection/collection.dart';
import 'package:drift/drift.dart' show Value;
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:flutter/material.dart';
import 'package:subtracks/l10n/app_localizations.dart';
import 'package:flutter_hooks/flutter_hooks.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../../database/database.dart';
import '../../log.dart';
import '../../models/settings.dart';
import '../../services/settings_service.dart';
import '../items.dart';
import '../snackbars.dart';

// ✨ 1. 声明连接模式枚举
enum ConnectionMode { public, lan, hybrid }

@RoutePage()
class SourcePage extends HookConsumerWidget {
  final int? id;

  const SourcePage({
    super.key,
    @pathParam this.id,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final source = ref.watch(settingsServiceProvider.select(
      (value) => value.sources.singleWhereOrNull((e) => e.id == id)
          as SubsonicSettings?,
    ));
    final form = useState(GlobalKey<FormState>()).value;
    final theme = Theme.of(context);
    final l = AppLocalizations.of(context); // ✨ 完美的全局本地化依赖
    final isSaving = useState(false);
    final isDeleting = useState(false);

    // ✨ 2. 初始化连接模式状态
    final connectionMode = useState<ConnectionMode>(ConnectionMode.public);

    // ✨ 3. 输入框控制器初始化，完全保留原有数据的 initialValue 回填
    final addressController =
        useTextEditingController(text: source?.address.toString());
    final usernameController = useTextEditingController(text: source?.username);
    final passwordController = useTextEditingController(text: source?.password);

    final lanAddressController = useTextEditingController();
    final portController = useTextEditingController();

    return WillPopScope(
      onWillPop: () async => !isSaving.value && !isDeleting.value,
      child: Scaffold(
        appBar: AppBar(),
        body: Form(
          key: form,
          child: AutofillGroup(
            child: ListView(
              padding: EdgeInsets.zero,
              children: [
                const SizedBox(height: 32 - kToolbarHeight),
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  child: Text(
                    source == null
                        ? l.settingsServersActionsAdd
                        : l.settingsServersActionsEdit,
                    style: theme.textTheme.displaySmall,
                  ),
                ),

                // ─── ✨ 4. 插入完全国际化的分段连接模式选择器 ───
                Padding(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 16, vertical: 20),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        l.sourcePageConnectionModeTitle, // ✨ 国际化：'连接模式'
                        style: theme.textTheme.titleMedium?.copyWith(
                          fontWeight: FontWeight.bold,
                          color: theme.colorScheme.primary,
                        ),
                      ),
                      const SizedBox(height: 10),
                      SizedBox(
                        width: double.infinity,
                        child: SegmentedButton<ConnectionMode>(
                          segments: [
                            ButtonSegment(
                                value: ConnectionMode.public,
                                label: Text(l
                                    .sourcePageConnectionModePublic)), // ✨ '公网模式'
                            ButtonSegment(
                                value: ConnectionMode.lan,
                                label: Text(l
                                    .sourcePageConnectionModeLan)), // ✨ '局域网模式'
                            ButtonSegment(
                                value: ConnectionMode.hybrid,
                                label: Text(l
                                    .sourcePageConnectionModeHybrid)), // ✨ '公网+局域网'
                          ],
                          selected: {connectionMode.value},
                          onSelectionChanged: (newSelection) {
                            connectionMode.value = newSelection.first;
                          },
                        ),
                      ),
                    ],
                  ),
                ),

                // ✨ 修正后的代码：
                Padding(
                  padding: const EdgeInsets.only(left: 16, right: 16, top: 4),
                  child: Text(
                    l.sourcePageServerConfigTitle,
                    style: theme.textTheme.titleMedium?.copyWith(
                      fontWeight: FontWeight.bold,
                      color: theme.colorScheme.primary,
                    ),
                  ),
                ),

                // 📥 框 2: 地址输入框 (全模式通用，但标签文本会自适应跟着连接模式做智能联动)
                _LabeledFormInput(
                  controller: addressController,
                  label: connectionMode.value == ConnectionMode.lan
                      ? l.sourcePageFieldLanAddress // ✨ 局域网模式下变为 '局域网地址'
                      : l.settingsServersFieldsAddress, // 公网/双模下为标准 '地址'
                  keyboardType: TextInputType.url,
                  autofillHints: const [AutofillHints.url],
                  required: true,
                  validator: (value, label) {
                    if (!value!.contains(RegExp(r'https?:\/\/'))) {
                      return '$label must be a valid URL';
                    }
                    return null;
                  },
                ),

                // 📥 框 3: 局域网地址 (🛡️ 仅在 [公网+局域网] 混合双模下，动态弹射展示)
                if (connectionMode.value == ConnectionMode.hybrid)
                  _LabeledFormInput(
                    controller: lanAddressController,
                    label: l.sourcePageFieldLanAddress, // ✨ 国际化：'局域网地址'
                    hint: l
                        .sourcePageFieldLanAddressHint, // ✨ 提示：'例如: 192.168.1.100'
                    required: true,
                    keyboardType: TextInputType.url,
                    validator: (value, label) {
                      if (!value!.contains(RegExp(r'https?:\/\/'))) {
                        return '$label must be a valid URL';
                      }
                      return null;
                    },
                  ),

                // 📥 框 4: 端口框 (🛡️ 在 [局域网模式] 或 [公网+局域网] 混合双模下，弹射显示)
                if (connectionMode.value == ConnectionMode.lan ||
                    connectionMode.value == ConnectionMode.hybrid)
                  _LabeledFormInput(
                    controller: portController,
                    label: l.sourcePageFieldPort, // ✨ 国际化：'端口'
                    hint:
                        l.sourcePageFieldPortHint, // ✨ 提示：'Navidrome 默认: 4533'
                    required: true,
                    keyboardType: TextInputType.number,
                  ),

                // 📥 框 5: 用户名 (全模式通用)
                _LabeledFormInput(
                  controller: usernameController,
                  label: l.settingsServersFieldsUsername,
                  autofillHints: const [AutofillHints.username],
                  required: true,
                ),

                // 📥 框 6: 密码 (全模式通用)
                _LabeledFormInput(
                  controller: passwordController,
                  label: l.settingsServersFieldsPassword,
                  obscureText: true,
                  autofillHints: const [AutofillHints.password],
                  required: true,
                ),

                const SizedBox(height: 32),

                // 登录/保存按钮：与设置页「退出当前账户」同款居中描边药丸，
                // 直接放在输入框下面正中，不再用悬浮 FAB。
                Center(
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    child: OutlinedButton.icon(
                      style: OutlinedButton.styleFrom(
                        side: BorderSide(
                            color: theme.colorScheme.primary, width: 1.5),
                        foregroundColor: theme.colorScheme.primary,
                        padding: const EdgeInsets.symmetric(
                            horizontal: 32, vertical: 12),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(100),
                        ),
                      ),
                      icon: isSaving.value
                          ? const SizedBox(
                              height: 20,
                              width: 20,
                              child: CircularProgressIndicator(strokeWidth: 2),
                            )
                          : Icon(
                              source == null
                                  ? Icons.login_rounded
                                  : Icons.save_rounded,
                              size: 20),
                      label: Text(
                        l.settingsServersActionsSave,
                        style: const TextStyle(
                            fontSize: 15, fontWeight: FontWeight.bold),
                      ),
                      onPressed: !isSaving.value && !isDeleting.value
                          ? () async {
                                final router = context.router;
                                if (!form.currentState!.validate()) return;

                                var error = false;
                                try {
                                  isSaving.value = true;

                                  final finalAddressStr = addressController.text.trim();
                                  final mode = connectionMode.value;

                                  // ─── ✨ 核心功能实现：根据模式有条件地向 Subsonic 实体打包投递 ───
                                  String? lanAddr;
                                  String? lanP;

                                  if (mode == ConnectionMode.lan) {
                                    // 局域网模式：主地址就是内网地址，端口直接揉进主 URL 传下去
                                    final rawAddr = addressController.text.trim();
                                    final port = portController.text.trim();
                                    final cleanAddr = rawAddr.endsWith('/')
                                        ? rawAddr.substring(0, rawAddr.length - 1)
                                        : rawAddr;

                                    lanAddr = cleanAddr;
                                    lanP = port;
                                  } else if (mode == ConnectionMode.hybrid) {
                                    // 双模模式：主地址放公网域名，内网专属字段存放备用 IP
                                    lanAddr = lanAddressController.text.trim();
                                    lanP = portController.text.trim();
                                  }

                                  // 服务器名称不再让用户填：新建时用地址 host，
                                  // 编辑时保留原名。明文发送选项已砍，固定 token 认证。
                                  final effectiveAddress = Uri.parse(
                                      mode == ConnectionMode.lan
                                          ? '$lanAddr:$lanP'
                                          : finalAddressStr);
                                  final derivedName =
                                      source?.name ?? effectiveAddress.host;

                                  if (source != null) {
                                    await ref
                                        .read(settingsServiceProvider.notifier)
                                        .updateSource(
                                          source.copyWith(
                    name: derivedName,
                    address: Uri.parse(mode == ConnectionMode.lan
                        ? '$lanAddr:$lanP'
                        : finalAddressStr),
                    username: usernameController.text.trim(),
                    password: passwordController.text.trim(),
                    useTokenAuth: true,
                    lanAddress: lanAddr, 
                    lanPort: lanP, 
                                          ),
                                        );
                                  } else {
                                    await ref
                                        .read(settingsServiceProvider.notifier)
                                        .createSource(
                                          SourcesCompanion.insert(
                    name: derivedName,
                    address: Uri.parse(mode == ConnectionMode.lan
                        ? '$lanAddr:$lanP'
                        : finalAddressStr),
                                          ),
                                          SubsonicSourcesCompanion.insert(
                    features: IList(),
                    username: usernameController.text.trim(),
                    password: passwordController.text.trim(),
                    useTokenAuth: const Value(true),
                    // ✨ 写入扩容字段
                    lanAddress: Value(lanAddr),
                    lanPort: Value(lanP),
                                          ),
                                        );
                                  }
                                } catch (e, st) {
                                  showErrorSnackbar(context, e.toString());
                                  log.severe('Saving source', e, st);
                                  error = true;
                                } finally {
                                  isSaving.value = false;
                                }

                                if (!error) router.pop();
                            }
                          : null,
                    ),
                  ),
                ),

                if (source != null && source.isActive != true) ...[
                  const SizedBox(height: 16),
                  Center(
                    child: TextButton.icon(
                      style: TextButton.styleFrom(
                        foregroundColor: theme.colorScheme.error,
                      ),
                      icon: isDeleting.value
                          ? SizedBox(
                              height: 20,
                              width: 20,
                              child: CircularProgressIndicator(
                                strokeWidth: 2,
                                color: theme.colorScheme.error,
                              ),
                            )
                          : const Icon(Icons.delete_forever_rounded,
                              size: 20),
                      label: Text(l.settingsServersActionsDelete),
                      onPressed: !isSaving.value && !isDeleting.value
                          ? () async {
                                final router = context.router;

                                try {
                                  isDeleting.value = true;
                                  await ref
                                      .read(settingsServiceProvider.notifier)
                                      .deleteSource(source.id);
                                } finally {
                                  isDeleting.value = false;
                                }

                                router.pop();
                            }
                          : null,
                    ),
                  ),
                ],

                const FabPadding(),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// 💡 规范化内聚输入框，完美保留原作者表单验证链条
class _LabeledFormInput extends StatelessWidget {
  final TextEditingController controller;
  final String label;
  final String? hint; // ✨ 允许传入国际化 Hint 占位提示符
  final bool obscureText;
  final bool required;
  final TextInputType? keyboardType;
  final Iterable<String>? autofillHints;
  final String? Function(String? value, String label)? validator;

  const _LabeledFormInput({
    required this.controller,
    required this.label,
    this.hint,
    this.obscureText = false,
    this.required = false,
    this.keyboardType,
    this.autofillHints,
    this.validator,
  });

  String? _requiredValidator(String? value) {
    if (value == null || value.isEmpty) {
      return '$label is required';
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const SizedBox(height: 20),
          Text(label, style: theme.textTheme.titleMedium),
          const SizedBox(height: 6),
          TextFormField(
            controller: controller,
            obscureText: obscureText,
            keyboardType: keyboardType,
            autofillHints: autofillHints,
            style: theme.textTheme.bodyMedium, // 遵循全局输入框 bodyMedium 常规字体大小规范
            decoration: hint != null
                ? InputDecoration(
                    hintText: hint,
                    hintStyle: theme.textTheme.bodyMedium?.copyWith(
                      color:
                          theme.colorScheme.onSurfaceVariant.withOpacity(0.6),
                    ),
                  )
                : null,
            validator: (value) {
              String? error;
              if (required) {
                error = _requiredValidator(value);
                if (error != null) {
                  return error;
                }
              }
              if (validator != null) {
                return validator!(value, label);
              }
              return null;
            },
          ),
        ],
      ),
    );
  }
}
