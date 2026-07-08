import 'dart:io';
import 'package:connectivity_plus/connectivity_plus.dart';
import '../models/settings.dart';

class LanConnectionInterceptor {
  static String? _cachedBestUrl;
  static ConnectivityResult? _lastNetworkState;
  static DateTime? _cacheTimestamp;
  static const _cacheTtl = Duration(seconds: 30);

  static void clearCache() {
    _cachedBestUrl = null;
    _lastNetworkState = null;
    _cacheTimestamp = null;
  }

  static String? getCurrentlyCachedUrl() {
    if (_cacheTimestamp == null || DateTime.now().difference(_cacheTimestamp!) > _cacheTtl) {
      return null; 
    }
    return _cachedBestUrl;
  }

  static Future<String> resolveBestUrl(SubsonicSettings source) async {
    dynamic dynamicSource = source;
    String? rawLanAddress;
    String? rawLanPort;
    
    try {
      rawLanAddress = dynamicSource.lanAddress;
      rawLanPort = dynamicSource.lanPort;
    } catch (_) {}

    if (rawLanAddress == null || rawLanAddress.isEmpty) {
      return source.address.toString();
    }

    final currentConnectivity = await Connectivity().checkConnectivity();

    if (currentConnectivity == ConnectivityResult.none) {
      return source.address.toString();
    }

    final now = DateTime.now();
    
    // 1. 缓存有效且网络未变，直接返回
    if (_cachedBestUrl != null && 
        _lastNetworkState == currentConnectivity &&
        _cacheTimestamp != null && 
        now.difference(_cacheTimestamp!) < _cacheTtl) {
      return _cachedBestUrl!;
    }

    _lastNetworkState = currentConnectivity;

    // ─── 终极优化 1：物理网路隔离 ───
    // 如果当前是蜂窝移动网络（4G/5G），且你配置的内网是普通的局域网 IP（以 192.168 或 10.0.x 开头）
    // 除非用户正在挂载异地组网，否则这个 IP 是绝对不通的。
    // 为了防止网卡假死，如果我们上一次已经探测出是公网，在移动网络下 30 秒内直接跳过探测，秒切公网！
    if (currentConnectivity == ConnectivityResult.mobile && 
        _cachedBestUrl == source.address.toString() &&
        _cacheTimestamp != null && 
        now.difference(_cacheTimestamp!) < _cacheTtl) {
      return source.address.toString();
    }

    // ─── 终极优化 2：用 Future.any 强行掐断底层操作系统假死 ───
    try {
      final uri = Uri.parse(rawLanAddress);
      final host = uri.host;
      final port = int.tryParse(rawLanPort ?? '4533') ?? 4533;

      // 让真实的 Socket 连接和我们的绝对计时器进行“赛跑”
      final isLanAvailable = await Future.any<bool>([
        // 赛跑选手 1：真实的内网连接
        Socket.connect(host, port, timeout: const Duration(milliseconds: 300))
            .then((socket) {
              socket.destroy();
              return true; // 准时连通，赢了
            }),
        // 赛跑选手 2：绝对强行掐断计时器
        Future.delayed(const Duration(milliseconds: 300)).then((_) => false), // 超时了，输了
      ]);

      if (isLanAvailable) {
        final cleanAddr = rawLanAddress.endsWith('/') 
            ? rawLanAddress.substring(0, rawLanAddress.length - 1) 
            : rawLanAddress;
            
        _cachedBestUrl = '$cleanAddr:$port';
        _cacheTimestamp = DateTime.now();
        return _cachedBestUrl!;
      } else {
        // 说明 300ms 赛跑输了，强制判定内网不可达
        throw Exception("LAN timeout via racing timer");
      }
    } catch (_) {
      // ───降级保护：一旦内网有任何连不通，立刻将状态清洗为公网 ───
      _cachedBestUrl = source.address.toString();
      _cacheTimestamp = DateTime.now();
      return _cachedBestUrl!;
    }
  }
}