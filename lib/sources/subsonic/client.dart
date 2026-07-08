import 'dart:convert';
import 'dart:math';

import 'package:collection/collection.dart';
import 'package:crypto/crypto.dart';
import 'package:http/http.dart';
import 'package:xml/xml.dart';

import '../../log.dart';
import '../../models/settings.dart';
import '../../services/lan_interceptor.dart';
import 'xml.dart';

class SubsonicException implements Exception {
  final XmlElement xml;

  late int code;
  late String message;

  SubsonicException(this.xml) {
    try {
      final error = xml.getElement('error')!;
      code = int.parse(error.getAttribute('code')!);
      message = error.getAttribute('message')!;
    } catch (err) {
      code = -1;
      message = 'Unknown error.';
    }
  }

  @override
  String toString() => 'SubsonicException [$code]: $message';
}

class SubsonicClient {
  final SubsonicSettings opt;
  final BaseClient http;

  SubsonicClient(this.opt, this.http);

  String _salt() {
    final r = Random();
    return String.fromCharCodes(
      List.generate(4, (index) => r.nextInt(92) + 33),
    );
  }

  Map<String, String> _params() {
    final Map<String, String> p = {};
    p['v'] = '1.13.0';
    p['c'] = 'subtracks';
    p['u'] = opt.username;

    if (opt.useTokenAuth) {
      p['s'] = _salt();
      p['t'] = md5.convert(utf8.encode(opt.password + p['s']!)).toString();
    } else {
      p['p'] = opt.password;
    }

    return p;
  }

  // 2. 重构原同步 uri 拼装方法，支持动态传入劫持后的最佳 Base URL
  Uri uri(
    String method, [
    Map<String, String?>? extraParams,
    String? overrideBaseUrl, // 增加可选参数，用于在运行时覆盖原公网 host
  ]) {
    // 默认回退使用原始公网配置
    var baseUri = opt.address;
    
    // 如果拦截器嗅探出了内网/组网地址，在这里进行动态域名拦截与替换
    if (overrideBaseUrl != null && overrideBaseUrl.isNotEmpty) {
      try {
        baseUri = Uri.parse(overrideBaseUrl);
      } catch (_) {}
    }

    final pathSegments = [...baseUri.pathSegments, 'rest', '$method.view'];

    _removeIdPrefix(extraParams);
    extraParams?.removeWhere((key, value) => value == null);
    final queryParameters = {
      ..._params(),
      ...(extraParams ?? {}),
    };

    return Uri(
      scheme: baseUri.scheme,
      host: baseUri.host,
      port: baseUri.hasPort ? baseUri.port : null,
      pathSegments: pathSegments,
      queryParameters: queryParameters,
    );
  }

  // 3. 拦截 get 方法（接管所有 API 交互：同步同步媒体库、歌单等网络大盘）
  Future<SubsonicResponse> get(
    String method, [
    Map<String, String?>? extraParams,
  ]) async {
    // 发送网络请求前一秒，让拦截器在 350ms 内极速嗅探出当前的最佳网络基址（内网/异地组网/公网）
    final bestBaseUrl = await LanConnectionInterceptor.resolveBestUrl(opt);

    // 将探测出的最佳地址传入 uri 生成器，完成请求劫持
    final finalUri = uri(method, extraParams, bestBaseUrl);

    final res = await http.get(finalUri);
    final subsonicResponse =
        SubsonicResponse(XmlDocument.parse(utf8.decode(res.bodyBytes)));
    if (subsonicResponse.status == Status.failed) {
      final error = SubsonicException(subsonicResponse.xml);
      log.severe('Subsonic error', error);
      throw error;
    }

    return subsonicResponse;
  }

  Future<void> test() => get('ping');

  Future<bool> testFeature(SubsonicFeature feature) async {
    switch (feature) {
      case SubsonicFeature.emptyQuerySearch:
        final res = await get(
          'search3',
          {'query': '""', 'songCount': '1'},
        );
        return res.xml.findAllElements('song').isNotEmpty;
      default:
        return false;
    }
  }

  static const _idsWithPrefix = {
    'id',
    'playlistId',
    'songIdToAdd',
    'albumId',
    'artistId',
  };

  static const _idPrefixMatch =
      r'(artist\.|album\.|playlist\.|song\.|coverArt\.)';

  void _removeIdPrefix(Map<String, String?>? params) {
    if (params == null) return;

    for (var key in params.keys) {
      if (!_idsWithPrefix.contains(key)) continue;
      if (params[key] == null) continue;

      final hasPrefix = params[key]!.startsWith(RegExp(_idPrefixMatch));
      if (!hasPrefix) continue;

      params[key] = params[key]?.split('.').slice(1).join('');
    }
  }
}