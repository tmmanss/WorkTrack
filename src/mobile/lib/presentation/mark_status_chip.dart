import 'package:flutter/material.dart';

import '../data/attendance_models.dart';
import 'strings.dart';
import 'theme.dart';

class MarkStatusChip extends StatelessWidget {
  const MarkStatusChip(this.status, {super.key});

  final MarkStatus status;

  @override
  Widget build(BuildContext context) {
    final look = StatusLook.of(status);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: look.background,
        borderRadius: BorderRadius.circular(12),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(look.icon, size: 14, color: look.color),
          const SizedBox(width: 4),
          Text(
            Strings.markStatus(status),
            style: TextStyle(color: look.color, fontWeight: FontWeight.w600),
          ),
        ],
      ),
    );
  }
}
