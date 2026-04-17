import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

const _channel = MethodChannel('stop_sosmed/control');

void main() {
  runApp(const StopSosmedApp());
}

class StopSosmedApp extends StatelessWidget {
  const StopSosmedApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Stop Sosmed',
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: Colors.teal),
        useMaterial3: true,
      ),
      home: const HomePage(),
    );
  }
}

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  Timer? _timer;
  int _totalMs = 0;
  String _currentApp = '-';
  bool _isMonitoring = false;

  @override
  void initState() {
    super.initState();
    _refreshStatus();
    _timer = Timer.periodic(
      const Duration(seconds: 2),
      (_) => _refreshStatus(),
    );
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  Future<void> _refreshStatus() async {
    try {
      final result = await _channel.invokeMapMethod<String, dynamic>(
        'getStatus',
      );
      if (!mounted || result == null) return;
      setState(() {
        _totalMs = (result['totalMs'] ?? 0) as int;
        _currentApp = (result['currentApp'] ?? '-') as String;
        _isMonitoring = (result['isMonitoring'] ?? false) as bool;
      });
    } catch (_) {}
  }

  String _formatMs(int ms) {
    final totalSec = ms ~/ 1000;
    final h = totalSec ~/ 3600;
    final m = (totalSec % 3600) ~/ 60;
    final s = totalSec % 60;
    return '${h.toString().padLeft(2, '0')}:${m.toString().padLeft(2, '0')}:${s.toString().padLeft(2, '0')}';
  }

  @override
  Widget build(BuildContext context) {
    final progress30 = ((_totalMs / (30 * 60 * 1000)).clamp(0, 1.0)).toDouble();
    final progress60 = ((_totalMs / (60 * 60 * 1000)).clamp(0, 1.0)).toDouble();

    return Scaffold(
      appBar: AppBar(title: const Text('Stop Sosmed')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              'Waktu Sosmed Hari Ini',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 8),
            Text(
              _formatMs(_totalMs),
              style: Theme.of(context).textTheme.displaySmall,
            ),
            const SizedBox(height: 16),
            Text('Aplikasi aktif: $_currentApp'),
            const SizedBox(height: 6),
            Text(
              'Status monitoring: ${_isMonitoring ? "Aktif" : "Tidak aktif"}',
            ),
            const SizedBox(height: 16),
            const Text('Reminder 30 menit'),
            LinearProgressIndicator(value: progress30),
            const SizedBox(height: 12),
            const Text('Stop 60 menit'),
            LinearProgressIndicator(value: progress60),
            const SizedBox(height: 24),
            FilledButton(
              onPressed: () => _channel.invokeMethod('startMonitoring'),
              child: const Text('Mulai Monitoring'),
            ),
            const SizedBox(height: 8),
            OutlinedButton(
              onPressed: () => _channel.invokeMethod('stopMonitoring'),
              child: const Text('Stop Monitoring'),
            ),
            const SizedBox(height: 8),
            OutlinedButton(
              onPressed: () =>
                  _channel.invokeMethod('openAccessibilitySettings'),
              child: const Text('Buka Aksesibilitas'),
            ),
            const SizedBox(height: 8),
            OutlinedButton(
              onPressed: () => _channel.invokeMethod('openUsageSettings'),
              child: const Text('Buka Usage Access'),
            ),
            const SizedBox(height: 8),
            TextButton(
              onPressed: () => _channel.invokeMethod('resetToday'),
              child: const Text('Reset Hari Ini'),
            ),
          ],
        ),
      ),
    );
  }
}
