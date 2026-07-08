import 'dart:io';
import 'package:connectivity_plus/connectivity_plus.dart';
import '../models/settings.dart';

class LanConnectionInterceptor {
  static String? _cachedBestUrl;
  
  // 1. 将类型从 List 降级为单数枚举，完美对齐你的老版本插件
  static ConnectivityResult? _lastNetworkState;
  static String? getCurrentlyCachedUrl() {
    return _cachedBestUrl;
  }

  static void clearCache() {
    _cachedBestUrl = null;
    _lastNetworkState = null;
  }

  static Future<String> resolveBestUrl(SubsonicSettings source) async {
    //容错机制：由于模型字段可能还没生成完毕，先用动态调用防止由于没有字段导致编译失败
    dynamic dynamicSource = source;
    String? rawLanAddress;
    String? rawLanPort;
    
    try {
      rawLanAddress = dynamicSource.lanAddress;
      rawLanPort = dynamicSource.lanPort;
    } catch (_) {}

    // 如果压根没配局域网/内网地址，直接无脑返回公网地址
    if (rawLanAddress == null || rawLanAddress.isEmpty) {
      return source.address.toString();
    }

    // 获取当前手机的网络状态
    final currentConnectivity = await Connectivity().checkConnectivity();

    // 2. 修改为老版本的单数判断逻辑
    if (currentConnectivity == ConnectivityResult.none) {
      return source.address.toString();
    }

    // 3. 0延迟环境缓存
    if (_cachedBestUrl != null && _lastNetworkState == currentConnectivity) {
      return _cachedBestUrl!;
    }

    _lastNetworkState = currentConnectivity;

    // 4. 智能极速探测
    try {
      final uri = Uri.parse(rawLanAddress);
      final host = uri.host;
      final port = int.tryParse(rawLanPort ?? '4533') ?? 4533;

      final socket = await Socket.connect(
        host, 
        port, 
        timeout: const Duration(milliseconds: 350), 
      );
      socket.destroy();

      final cleanAddr = rawLanAddress.endsWith('/') 
          ? rawLanAddress.substring(0, rawLanAddress.length - 1) 
          : rawLanAddress;
          
      _cachedBestUrl = '$cleanAddr:$port';
      return _cachedBestUrl!;
    } catch (_) {
      _cachedBestUrl = source.address.toString();
      return _cachedBestUrl!;
    }
  }
}