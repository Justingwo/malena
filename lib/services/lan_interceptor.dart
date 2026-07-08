import 'dart:io';
import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:collection/collection.dart';
import '../models/settings.dart';

class LanConnectionInterceptor {
  static String? _cachedBestUrl;
  static List<ConnectivityResult>? _lastNetworkState;

  static void clearCache() {
    _cachedBestUrl = null;
    _lastNetworkState = null;
  }

  static Future<String> resolveBestUrl(SubsonicSettings source) async {
    // 1. 如果压根没配局域网/内网地址，直接无脑返回公网地址
    if (source.lanAddress == null || source.lanAddress!.isEmpty) {
      return source.address.toString();
    }

    // 获取当前手机的网络状态 (Wi-Fi, Mobile, None)
    final currentConnectivity = await Connectivity().checkConnectivity();

    // ─── ✨ 核心配置 1：如果是完全没有网络，直接返回原公网地址（让底层自行抛出断网异常） ───
    if (currentConnectivity.contains(ConnectivityResult.none)) {
      return source.address.toString();
    }
    // 如果网络环境（比如一直是 5G，或者一直连着这个 Wi-Fi）没有变，直接用上一次探测好的结果，0延迟
    if (_cachedBestUrl != null && _lastNetworkState != null) {
      if (const ListEquality().equals(_lastNetworkState, currentConnectivity)) {
        return _cachedBestUrl!;
      }
    }

    _lastNetworkState = currentConnectivity;
    // 不管此时是 Wi-Fi 还是 5G，只要你有内网地址，我们就直接通过 TCP 握手去探它！
    try {
      final uri = Uri.parse(source.lanAddress!);
      final host = uri.host;
      final port = int.tryParse(source.lanPort ?? '4533') ?? 4533;
      // 如果你在家里连真实 Wi-Fi，或者在外面开着 Tailscale 异地组网，TCP 握手一般在 10ms - 150ms 内肯定能回包
      // 如果你没开 Tailscale 且在外面，这个内网 IP 根本路由不过去，350ms 就会超时直接掐断，不会让用户感觉到卡顿
      final socket = await Socket.connect(
        host, 
        port, 
        timeout: const Duration(milliseconds: 350), 
      );
      socket.destroy(); // 探测成功，立即释放

      // 探测成功！说明无论是家里真内网，还是在外开着异地组网虚拟内网，现在都是通的！
      final cleanAddr = source.lanAddress!.endsWith('/') 
          ? source.lanAddress!.substring(0, source.lanAddress!.length - 1) 
          : source.lanAddress!;
          
      _cachedBestUrl = '$cleanAddr:$port';
      return _cachedBestUrl!;
    } catch (_) {
      // 350ms 内没探通，说明异地组网没开/或者内网不在，降级无缝走公网域名
      _cachedBestUrl = source.address.toString();
      return _cachedBestUrl!;
    }
  }
}