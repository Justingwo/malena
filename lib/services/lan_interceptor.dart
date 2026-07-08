import 'dart:io';
import 'package:connectivity_plus/connectivity_plus.dart';
import '../models/settings.dart'; // 引入你的 SubsonicSettings 实体

class LanConnectionInterceptor {
  // 核心智能检测：在发请求前一秒，动态判定是否需要将公网劫持替换为局域网直连
  static Future<String> resolveBestUrl(SubsonicSettings source) async {
    // 1. 如果压根没有配置过局域网直连 IP，无脑走原本的公网 URL
    if (source.lanAddress == null || source.lanAddress!.isEmpty) {
      return source.address.toString();
    }

    // 2. 判断当前手机有没有连上 Wi-Fi
    final connectivityResult = await Connectivity().checkConnectivity();
    if (!connectivityResult.contains(ConnectivityResult.wifi)) {
      // 没连 Wi-Fi 说明绝对在户外，走公网
      return source.address.toString();
    }

    // 3. 连了 Wi-Fi 也不一定是家里的 Wi-Fi。我们需要快速 Ping 一下局域网服务器
    try {
      // 提取出 IP 地址或者内网域名
      final uri = Uri.parse(source.lanAddress!);
      final host = uri.host;
      
      // 发送一个 800 毫秒极速超时的 Socket 连接测试，能连通说明绝对在家里
      final socket = await Socket.connect(
        host, 
        int.tryParse(source.lanPort ?? '4533') ?? 4533, 
        timeout: const Duration(milliseconds: 800),
      );
      socket.destroy(); // 连通后立刻销毁

      // 🎉 完美命中！返回拼接好的至尊内网高速直连基址
      final cleanAddr = source.lanAddress!.endsWith('/') 
          ? source.lanAddress!.substring(0, source.lanAddress!.length - 1) 
          : source.lanAddress!;
      return '$cleanAddr:${source.lanPort ?? "4533"}';
    } catch (_) {
      // 说明在外面蹭别人的 Wi-Fi，或者连着星巴克，内网无法直连，降级安全走公网
      return source.address.toString();
    }
  }
}