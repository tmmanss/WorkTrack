import 'package:flutter/material.dart';

void main() {
  runApp(const WorkTrackApp());
}

/// Root widget. Layers, state management and navigation are added in WT-19 (ADR-11).
class WorkTrackApp extends StatelessWidget {
  const WorkTrackApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'WorkTrack',
      theme: ThemeData(colorSchemeSeed: Colors.indigo),
      home: const Scaffold(
        body: Center(child: Text('WorkTrack')),
      ),
    );
  }
}
