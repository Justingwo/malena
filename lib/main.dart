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

  SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(
    statusBarColor: Colors.transparent,
    systemNavigationBarColor: Colors.transparent,
    systemNavigationBarDividerColor: Colors.transparent,
  ));

  runApp(const ProviderScope(child: MyApp()));
}