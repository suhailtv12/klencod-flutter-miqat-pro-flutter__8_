import 'dart:convert';
import 'dart:io';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import '../constants/app_constants.dart';

class AdhanTrack {
  final String name;
  final String url;
  final String source;

  const AdhanTrack({
    required this.name,
    required this.url,
    required this.source,
  });
}

class AdhanService {
  static const MethodChannel _channel =
      MethodChannel(AppConstants.nativeChannel);

  static const List<AdhanTrack> _curatedWorldAdhans = [
    AdhanTrack(
      name: 'الأذان المكي (AlAdhan CDN)',
      url: 'https://cdn.aladhan.com/audio/adhans/a1.mp3',
      source: 'مكة المكرمة · AlAdhan CDN',
    ),
    AdhanTrack(
      name: 'الأذان المدني (AlAdhan CDN)',
      url: 'https://cdn.aladhan.com/audio/adhans/a2.mp3',
      source: 'المدينة المنورة · AlAdhan CDN',
    ),
    AdhanTrack(
      name: 'أذان المسجد الأقصى (AlAdhan CDN)',
      url: 'https://cdn.aladhan.com/audio/adhans/a4.mp3',
      source: 'القدس الشريف · AlAdhan CDN',
    ),
    AdhanTrack(
      name: 'الأذان المصري (AlAdhan CDN)',
      url: 'https://cdn.aladhan.com/audio/adhans/a7.mp3',
      source: 'مصر · AlAdhan CDN',
    ),
    AdhanTrack(
      name: 'الأذان التركي (AlAdhan CDN)',
      url: 'https://cdn.aladhan.com/audio/adhans/a9.mp3',
      source: 'تركيا · AlAdhan CDN',
    ),
  ];

  static Future<String?> getAppFilesDir() async {
    try {
      return await _channel.invokeMethod<String>('getAppFilesDir');
    } catch (_) {
      return null;
    }
  }

  static String _safeFileName(String url) {
    final hash = url.codeUnits.fold<int>(17, (acc, c) => (acc * 31 + c) & 0x7fffffff);
    return 'adhan_$hash.mp3';
  }

  /// حفظ ملف الأذان داخل ذاكرة التطبيق ليعمل بدون إنترنت تماماً
  static Future<String> downloadForOffline(AdhanTrack track) async {
    if (!track.url.startsWith('http')) return track.url;
    final dirPath = await getAppFilesDir();
    if (dirPath == null || dirPath.isEmpty) {
      throw Exception('تعذر الوصول إلى مساحة الحفظ المحلية.');
    }
    final folder = Directory('$dirPath/adhans');
    if (!await folder.exists()) {
      await folder.create(recursive: true);
    }
    final file = File('${folder.path}/${_safeFileName(track.url)}');
    if (await file.exists() && await file.length() > 1000) {
      return file.path;
    }
    final res = await http
        .get(Uri.parse(track.url), headers: {'User-Agent': 'MiqatProApp/2.0'})
        .timeout(const Duration(seconds: 30));
    if (res.statusCode != 200 || res.bodyBytes.isEmpty) {
      throw Exception('تعذر تحميل ملف الأذان (${res.statusCode}).');
    }
    await file.writeAsBytes(res.bodyBytes, flush: true);
    return file.path;
  }

  static Future<String?> getOfflinePathIfExists(String url) async {
    if (!url.startsWith('http')) {
      return await File(url).exists() ? url : null;
    }
    final dirPath = await getAppFilesDir();
    if (dirPath == null) return null;
    final file = File('$dirPath/adhans/${_safeFileName(url)}');
    return (await file.exists() && await file.length() > 1000) ? file.path : null;
  }

  static Future<List<AdhanTrack>> fetchCatalog() async {
    try {
      final res = await http
          .get(
            Uri.parse(AppConstants.adhanGithubCatalog),
            headers: {
              'Accept': 'application/vnd.github+json',
              'User-Agent': 'MiqatProApp/2.0',
            },
          )
          .timeout(const Duration(seconds: 12));
      if (res.statusCode != 200) return _curatedWorldAdhans;
      final data = jsonDecode(res.body) as Map<String, dynamic>;
      final tree = (data['tree'] as List<dynamic>?) ?? [];
      final tracks = <AdhanTrack>[];
      for (final item in tree) {
        final m = item as Map<String, dynamic>;
        final path = (m['path'] ?? '').toString();
        if (m['type'] == 'blob' && path.toLowerCase().endsWith('.mp3')) {
          final encoded = path.split('/').map(Uri.encodeComponent).join('/');
          final name = Uri.decodeComponent(path.split('/').last)
              .replaceAll(RegExp(r'\.mp3$', caseSensitive: false), '')
              .replaceAll(RegExp(r'[_-]+'), ' ')
              .trim();
          tracks.add(AdhanTrack(
            name: name.isEmpty ? 'تسجيل أذان' : name,
            url: 'https://raw.githubusercontent.com/Kiwifu/adhan-mp3/main/$encoded',
            source: 'مكتبة الأذان العالمية (GitHub)',
          ));
        }
      }
      return tracks.isEmpty ? _curatedWorldAdhans : [..._curatedWorldAdhans, ...tracks];
    } catch (_) {
      return _curatedWorldAdhans;
    }
  }

  static Future<void> startNativeAdhanService({
    required String prayerName,
    required String prayerTime,
    required String audioUrl,
  }) async {
    final offline = await getOfflinePathIfExists(audioUrl);
    await _channel.invokeMethod('startAdhanService', {
      'prayerName': prayerName,
      'prayerTime': prayerTime,
      'audioUrl': offline ?? audioUrl,
    });
  }

  static Future<void> stopNativeAdhanService() async {
    await _channel.invokeMethod('stopAdhanService');
  }

  static Future<bool> showNativeOverlay({
    required String prayerName,
    required String prayerTime,
  }) async {
    return await _channel.invokeMethod<bool>('showOverlay', {
          'prayerName': prayerName,
          'prayerTime': prayerTime,
        }) ??
        false;
  }

  static Future<void> hideNativeOverlay() async {
    await _channel.invokeMethod('hideOverlay');
  }

  static Future<bool> scheduleExactAdhan({
    required int requestCode,
    required DateTime triggerAt,
    required String prayerName,
    required String prayerTime,
    required String audioUrl,
  }) async {
    final offline = await getOfflinePathIfExists(audioUrl);
    return await _channel.invokeMethod<bool>('scheduleExactAdhan', {
          'requestCode': requestCode,
          'triggerAtMillis': triggerAt.millisecondsSinceEpoch,
          'prayerName': prayerName,
          'prayerTime': prayerTime,
          'audioUrl': offline ?? audioUrl,
        }) ??
        false;
  }

  static Future<void> updateWidgets({
    required String nextName,
    required String nextTime,
    required String hijriDate,
    required String location,
    required String fajr,
    required String dhuhr,
    required String asr,
    required String maghrib,
    required String isha,
  }) async {
    try {
      await _channel.invokeMethod('updateWidgets', {
        'nextName': nextName,
        'nextTime': nextTime,
        'hijriDate': hijriDate,
        'location': location,
        'fajr': fajr,
        'dhuhr': dhuhr,
        'asr': asr,
        'maghrib': maghrib,
        'isha': isha,
      });
    } catch (_) {}
  }

  static Future<void> setPrayerLockConfig({
    required bool enabled,
    required bool requireOath,
  }) async {
    try {
      await _channel.invokeMethod('setPrayerLockConfig', {
        'enabled': enabled,
        'requireOath': requireOath,
      });
    } catch (_) {}
  }

  static Future<void> launchPrayerLockTest({
    required String prayerName,
    required String prayerTime,
    required bool requireOath,
  }) async {
    try {
      await _channel.invokeMethod('launchPrayerLockTest', {
        'prayerName': prayerName,
        'prayerTime': prayerTime,
        'requireOath': requireOath,
      });
    } catch (_) {}
  }
}
