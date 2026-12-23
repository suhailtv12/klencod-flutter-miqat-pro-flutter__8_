import 'package:audioplayers/audioplayers.dart';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import '../../core/services/adhan_service.dart';
import '../../core/services/permission_service.dart';
import '../../core/services/storage_service.dart';
import '../../core/theme/app_theme.dart';

class AdhanScreen extends StatefulWidget {
  const AdhanScreen({super.key});

  @override
  State<AdhanScreen> createState() => _AdhanScreenState();
}

class _AdhanScreenState extends State<AdhanScreen> {
  final AudioPlayer _player = AudioPlayer();
  List<AdhanTrack> _tracks = [];
  AdhanTrack? _selected;
  bool _loading = true;
  bool _playing = false;
  bool _downloading = false;
  bool _isCachedOffline = false;
  String _search = '';
  double _volume = 0.85;

  @override
  void initState() {
    super.initState();
    _loadCatalog();
    _player.onPlayerStateChanged.listen((s) {
      if (mounted) setState(() => _playing = s == PlayerState.playing);
    });
  }

  @override
  void dispose() {
    _player.dispose();
    super.dispose();
  }

  Future<void> _loadCatalog() async {
    final list = await AdhanService.fetchCatalog();
    final savedUrl = StorageService.selectedAdhanUrl;
    final found = list.firstWhere(
      (t) => t.url == savedUrl,
      orElse: () => list.first,
    );
    final offline = await AdhanService.getOfflinePathIfExists(found.url);
    if (mounted) {
      setState(() {
        _tracks = list;
        _selected = found;
        _isCachedOffline = offline != null;
        _loading = false;
      });
    }
  }

  Future<void> _selectTrack(AdhanTrack t) async {
    final offline = await AdhanService.getOfflinePathIfExists(t.url);
    setState(() {
      _selected = t;
      _isCachedOffline = offline != null;
    });
    await StorageService.setSelectedAdhanUrl(offline ?? t.url);
    await StorageService.setSelectedAdhanName(t.name);
  }

  Future<void> _downloadOffline() async {
    final t = _selected;
    if (t == null || _downloading) return;
    setState(() => _downloading = true);
    try {
      final path = await AdhanService.downloadForOffline(t);
      await StorageService.setSelectedAdhanUrl(path);
      await StorageService.setSelectedAdhanName(t.name);
      if (mounted) {
        setState(() {
          _downloading = false;
          _isCachedOffline = true;
        });
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('✓ تم حفظ الأذان محلياً — سيؤذن الآن بدون إنترنت'),
          ),
        );
      }
    } catch (e) {
      if (mounted) {
        setState(() => _downloading = false);
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(e.toString().replaceFirst('Exception: ', ''))),
        );
      }
    }
  }

  Future<void> _pickLocalFile() async {
    final result = await FilePicker.platform.pickFiles(type: FileType.audio);
    final path = result?.files.single.path;
    if (path == null) return;
    final track = AdhanTrack(
      name: result!.files.single.name,
      url: path,
      source: 'ملف من جهازك (بدون نت)',
    );
    setState(() {
      _selected = track;
      _isCachedOffline = true;
      _tracks = [track, ..._tracks];
    });
    await StorageService.setSelectedAdhanUrl(path);
    await StorageService.setSelectedAdhanName(track.name);
  }

  Future<void> _playPreview() async {
    if (_selected == null) return;
    await _player.setVolume(_volume);
    final offline = await AdhanService.getOfflinePathIfExists(_selected!.url);
    if (offline != null) {
      await _player.play(DeviceFileSource(offline));
    } else if (_selected!.url.startsWith('http')) {
      await _player.play(UrlSource(_selected!.url));
    } else {
      await _player.play(DeviceFileSource(_selected!.url));
    }
  }

  Future<void> _testBackgroundAdhan() async {
    if (_selected == null) return;
    await AdhanService.startNativeAdhanService(
      prayerName: 'الظهر (اختبار)',
      prayerTime: '12:00',
      audioUrl: _selected!.url,
    );
  }

  Future<void> _testOverlayCard() async {
    final canOverlay = await PermissionService.checkOverlayPermission();
    if (!canOverlay) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('يرجى أولاً تفعيل إذن الظهور فوق التطبيقات من تبويب «الأذونات».'),
        ),
      );
      await PermissionService.requestOverlayPermission();
      return;
    }
    await AdhanService.showNativeOverlay(
      prayerName: 'المغرب (تجربة)',
      prayerTime: '18:05',
    );
  }

  @override
  Widget build(BuildContext context) {
    final filtered = _tracks.where((t) {
      if (_search.isEmpty) return true;
      final q = _search.toLowerCase();
      return t.name.toLowerCase().contains(q) || t.source.toLowerCase().contains(q);
    }).toList();

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Text('مكتبة الأذان العالمية',
                        style: TextStyle(
                            fontSize: 18,
                            fontWeight: FontWeight.bold,
                            color: AppTheme.gold)),
                    Chip(
                      avatar: Icon(
                        _isCachedOffline ? Icons.offline_pin : Icons.cloud_outlined,
                        size: 16,
                        color: _isCachedOffline ? Colors.greenAccent : AppTheme.gold,
                      ),
                      label: Text(_isCachedOffline ? 'جاهز بدون نت' : 'يتطلب حفظاً'),
                      visualDensity: VisualDensity.compact,
                    ),
                  ],
                ),
                const SizedBox(height: 10),
                TextField(
                  decoration: const InputDecoration(
                    prefixIcon: Icon(Icons.search),
                    hintText: 'ابحث باسم المؤذن أو البلد (مكة، المدينة، مصر…) ',
                    border: OutlineInputBorder(),
                    isDense: true,
                  ),
                  onChanged: (v) => setState(() => _search = v.trim()),
                ),
                const SizedBox(height: 12),
                if (_loading)
                  const Center(child: CircularProgressIndicator())
                else
                  DropdownButtonFormField<AdhanTrack>(
                    value: filtered.contains(_selected)
                        ? _selected
                        : (filtered.isNotEmpty ? filtered.first : null),
                    isExpanded: true,
                    decoration: const InputDecoration(
                      labelText: 'اختر صوت المؤذن (${'العدد المتاح'})',
                      border: OutlineInputBorder(),
                    ),
                    items: filtered
                        .map((t) => DropdownMenuItem(
                              value: t,
                              child: Text('${t.name} · ${t.source}',
                                  overflow: TextOverflow.ellipsis),
                            ))
                        .toList(),
                    onChanged: (t) {
                      if (t != null) _selectTrack(t);
                    },
                  ),
                const SizedBox(height: 12),
                FilledButton.tonalIcon(
                  onPressed: _downloading ? null : _downloadOffline,
                  icon: _downloading
                      ? const SizedBox(
                          width: 16,
                          height: 16,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : Icon(_isCachedOffline
                          ? Icons.check_circle_outline
                          : Icons.download_for_offline_outlined),
                  label: Text(_isCachedOffline
                      ? 'محفوظ ويعمل بدون إنترنت'
                      : 'حفظ هذا الأذان للعمل بدون نت'),
                ),
                const SizedBox(height: 10),
                Row(
                  children: [
                    const Text('الصوت'),
                    Expanded(
                      child: Slider(
                        value: _volume,
                        onChanged: (v) {
                          setState(() => _volume = v);
                          _player.setVolume(v);
                        },
                      ),
                    ),
                    Text('${(_volume * 100).round()}%'),
                  ],
                ),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: _playPreview,
                        icon: Icon(_playing ? Icons.replay : Icons.play_arrow),
                        label: const Text('تشغيل / اختبار'),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: OutlinedButton.icon(
                        onPressed: () {
                          _player.stop();
                          AdhanService.stopNativeAdhanService();
                        },
                        icon: const Icon(Icons.stop),
                        label: const Text('إيقاف الكل'),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 10),
                OutlinedButton.icon(
                  onPressed: _pickLocalFile,
                  icon: const Icon(Icons.audio_file),
                  label: const Text('إضافة ملف أذان من الهاتف'),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 14),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Text('تجربة الظهور فوق شاشة القفل والشاشة المطفأة',
                    style: TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.bold,
                        color: AppTheme.gold)),
                const SizedBox(height: 8),
                const Text(
                  'عند حلول وقت الصلاة يستيقظ الهاتف وتظهر واجهة الأذان الفاخرة فوق شاشة القفل مع تشغيل الأذان المحفوظ بدون إنترنت.',
                  style: TextStyle(fontSize: 13),
                ),
                const SizedBox(height: 12),
                FilledButton.tonalIcon(
                  onPressed: _testBackgroundAdhan,
                  icon: const Icon(Icons.notifications_active),
                  label: const Text('اختبار الأذان عبر Foreground Service'),
                ),
                const SizedBox(height: 8),
                FilledButton.tonalIcon(
                  onPressed: _testOverlayCard,
                  icon: const Icon(Icons.layers),
                  label: const Text('تجربة البطاقة العائمة فوق التطبيقات'),
                ),
                const SizedBox(height: 8),
                FilledButton.icon(
                  onPressed: () => AdhanService.launchPrayerLockTest(
                    prayerName: 'المغرب',
                    prayerTime: '18:05',
                    requireOath: StorageService.prayerLockRequireOath,
                  ),
                  icon: const Icon(Icons.lock_clock),
                  label: const Text('تجربة شاشة الأذان والقفل باليمين'),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}
