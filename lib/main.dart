import 'package:flutter/material.dart';
import 'package:flutter/services.dart'; // 确保引入了系统服务
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:stack_trace/stack_trace.dart' as stack_trace;
import 'package:worker_manager/worker_manager.dart';

import 'app/app.dart';
import 'log.dart';

void main() async {
  FlutterError.demangleStackTrace = (StackTrace stack) {
    if (stack is stack_trace.Trace) return stack.vmTrace;
    if (stack is stack_trace.Chain) return stack.toTrace().vmTrace;
    return stack;
  };

  await Executor().warmUp();
  
  // ✨ 1. 确保这一行在所有 SystemChrome 之前执行
  WidgetsFlutterBinding.ensureInitialized();

  await initLogging();

  // ✨ 2. 开启边缘到边缘布局
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);

  // ✨ 3. 补齐这一步：显式强制系统导航栏透明，并让图标自动反转颜色
  SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(
    // 强制底部三键/手持指示条背景完全透明
    systemNavigationBarColor: Colors.transparent,
    // 强制底部导航栏分割线透明（部分机型适用）
    systemNavigationBarDividerColor: Colors.transparent,
    // 设置为 light 会让系统自动根据页面底色去适配虚拟按键的明暗（暗底白字，亮底黑字）
    systemNavigationBarIconBrightness: Brightness.light,
  ));

  runApp(const ProviderScope(child: MyApp()));
}