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
    final l = AppLocalizations.of(context);
    final isSaving = useState(false);
    final isDeleting = useState(false);

    // ✨ 2. 初始化连接模式状态，如果原有的地址包含内网特殊特征可自行在此判定，默认初始化为公网
    final connectionMode = useState<ConnectionMode>(ConnectionMode.public);

    // ✨ 3. 将六个全量输入框的 TextEditingController 提升到页面根部
    // 原有的 4 个通用字段直接读取 initialValue
    final nameController = useTextEditingController(text: source?.name);
    final addressController = useTextEditingController(text: source?.address.toString());
    final usernameController = useTextEditingController(text: source?.username);
    final passwordController = useTextEditingController(text: source?.password);
    
    // 新增的 2 个内网穿透与多节点扩展字段
    final lanAddressController = useTextEditingController();
    final portController = useTextEditingController();

    final forcePlaintextPassword = useState(!(source?.useTokenAuth ?? true));
    final forcePlaintextSwitch = SwitchListTile(
      value: forcePlaintextPassword.value,
      title: Text(l.settingsServersOptionsForcePlaintextPasswordTitle),
      subtitle: forcePlaintextPassword.value
          ? Text(l.settingsServersOptionsForcePlaintextPasswordDescriptionOn)
          : Text(l.settingsServersOptionsForcePlaintextPasswordDescriptionOff),
      onChanged: (value) => forcePlaintextPassword.value = value,
    );

    return WillPopScope(
      onWillPop: () async => !isSaving.value && !isDeleting.value,
      child: Scaffold(
        appBar: AppBar(
          forceMaterialTransparency: true,
        ),
        floatingActionButton: Row(
          mainAxisAlignment: MainAxisAlignment.end,
          children: [
            if (source != null && source.isActive != true)
              FloatingActionButton(
                backgroundColor: theme.colorScheme.tertiaryContainer,
                foregroundColor: theme.colorScheme.onTertiaryContainer,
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
                child: isDeleting.value
                    ? SizedBox(
                        height: 24,
                        width: 24,
                        child: CircularProgressIndicator(
                          color: theme.colorScheme.onTertiaryContainer,
                        ),
                      )
                    : const Icon(Icons.delete_forever_rounded),
              ),
            const SizedBox(width: 12),
            FloatingActionButton.extended(
              heroTag: null,
              icon: isSaving.value
                  ? const SizedBox(
                      height: 24,
                      width: 24,
                      child: CircularProgressIndicator(),
                    )
                  : const Icon(Icons.save_rounded),
              label: Text(l.settingsServersActionsSave),
              onPressed: !isSaving.value && !isDeleting.value
                  ? () async {
                      final router = context.router;
                      if (!form.currentState!.validate()) {
                        return;
                      }

                      var error = false;
                      try {
                        isSaving.value = true;
                        
                        // 🧪 提示：你在这里可以根据 connectionMode.value 的不同，
                        // 来有条件地组装 addressController.text 和端口等发给下游数据库。
                        final finalAddressStr = addressController.text.trim();

                        if (source != null) {
                          await ref
                              .read(settingsServiceProvider.notifier)
                              .updateSource(
                                source.copyWith(
                                  name: nameController.text.trim(),
                                  address: Uri.parse(finalAddressStr),
                                  username: usernameController.text.trim(),
                                  password: passwordController.text.trim(),
                                  useTokenAuth: !forcePlaintextPassword.value,
                                ),
                              );
                        } else {
                          await ref
                              .read(settingsServiceProvider.notifier)
                              .createSource(
                                SourcesCompanion.insert(
                                  name: nameController.text.trim(),
                                  address: Uri.parse(finalAddressStr),
                                ),
                                SubsonicSourcesCompanion.insert(
                                  features: IList(),
                                  username: usernameController.text.trim(),
                                  password: passwordController.text.trim(),
                                  useTokenAuth:
                                      Value(!forcePlaintextPassword.value),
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

                      if (!error) {
                        router.pop();
                      }
                    }
                  : null,
            ),
          ],
        ),
        body: Form(
          key: form,
          child: AutofillGroup(
            child: ListView(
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
                
                // ─── ✨ 4. 插入全新设计的模式选择器 (SegmentedButton) ───
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 20),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '连接模式',
                        style: theme.textTheme.titleMedium?.copyWith(
                          fontWeight: FontWeight.bold,
                          color: theme.colorScheme.primary,
                        ),
                      ),
                      const SizedBox(height: 10),
                      SizedBox(
                        width: double.infinity,
                        child: SegmentedButton<ConnectionMode>(
                          segments: const [
                            ButtonSegment(value: ConnectionMode.public, label: Text('公网模式')),
                            ButtonSegment(value: ConnectionMode.lan, label: Text('局域网模式')),
                            ButtonSegment(value: ConnectionMode.hybrid, label: Text('公网+局域网')),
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

                // 📥 框 1: 服务名称 (全模式通用)
                _LabeledFormInput(
                  controller: nameController,
                  label: l.settingsServersFieldsName,
                  required: true,
                ),

                // 📥 框 2: 地址框 (全模式通用，但文案自适应联动变化)
                _LabeledFormInput(
                  controller: addressController,
                  label: connectionMode.value == ConnectionMode.lan 
                      ? '局域网地址' 
                      : l.settingsServersFieldsAddress,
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

                // 📥 框 3: 局域网地址 (🛡️ 仅在 [公网+局域网] 混合双模下弹射显示)
                if (connectionMode.value == ConnectionMode.hybrid)
                  _LabeledFormInput(
                    controller: lanAddressController,
                    label: '局域网地址',
                    required: true,
                    keyboardType: TextInputType.url,
                    validator: (value, label) {
                      if (!value!.contains(RegExp(r'https?:\/\/'))) {
                        return '$label must be a valid URL';
                      }
                      return null;
                    },
                  ),

                // 📥 框 4: 端口框 (🛡️ 在 [局域网模式] 或 [公网+局域网] 混合双模下显示)
                if (connectionMode.value == ConnectionMode.lan ||
                    connectionMode.value == ConnectionMode.hybrid)
                  _LabeledFormInput(
                    controller: portController,
                    label: '端口',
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

                const SizedBox(height: 24),
                forcePlaintextSwitch,
                const FabPadding(),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// 💡 5. 重构局部高级输入框组件，摆脱传统的固化实例锁死限制
class _LabeledFormInput extends StatelessWidget {
  final TextEditingController controller;
  final String label;
  final bool obscureText;
  final bool required;
  final TextInputType? keyboardType;
  final Iterable<String>? autofillHints;
  final String? Function(String? value, String label)? validator;

  const _LabeledFormInput({
    required this.controller,
    required this.label,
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
            style: theme.textTheme.bodyMedium, // 贴合我们之前修复过的输入框常规字体规范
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