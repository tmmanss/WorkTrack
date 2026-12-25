import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/models.dart';
import '../state/providers.dart';
import '../state/session_notifier.dart';
import 'strings.dart';

/// Own profile, workplaces and schedule (FR-05, FR-11).
class ProfileScreen extends ConsumerStatefulWidget {
  const ProfileScreen({super.key});

  @override
  ConsumerState<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends ConsumerState<ProfileScreen> {
  bool _loggingOut = false;

  Future<void> _logOut() async {
    setState(() => _loggingOut = true);
    await ref.read(sessionProvider.notifier).logout();
  }

  @override
  Widget build(BuildContext context) {
    final profile = ref.watch(profileProvider);
    return Scaffold(
      appBar: AppBar(title: const Text(Strings.profile)),
      body: RefreshIndicator(
        onRefresh: () =>
            ref.refresh(profileProvider.future).then((_) {}, onError: (_) {}),
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            ...switch (profile) {
              AsyncValue(isLoading: true, hasValue: false) => const [
                Padding(
                  padding: EdgeInsets.all(48),
                  child: Center(child: CircularProgressIndicator()),
                ),
              ],
              AsyncError(:final error) => [_LoadError(error)],
              AsyncValue(:final value?) => [
                _Person(value),
                const SizedBox(height: 16),
                _WorkDetails(value),
              ],
              _ => const <Widget>[],
            },
            const SizedBox(height: 16),
            FilledButton.tonalIcon(
              onPressed: _loggingOut ? null : _logOut,
              icon: const Icon(Icons.logout),
              label: const Text(Strings.logOut),
            ),
          ],
        ),
      ),
    );
  }
}

class _LoadError extends ConsumerWidget {
  const _LoadError(this.error);

  final Object error;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          children: [
            Text(Strings.error(error), textAlign: TextAlign.center),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: () => ref.invalidate(profileProvider),
              child: const Text(Strings.retry),
            ),
          ],
        ),
      ),
    );
  }
}

class _Person extends StatelessWidget {
  const _Person(this.profile);

  final Profile profile;

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return Card(
      child: ListTile(
        contentPadding: const EdgeInsets.all(16),
        leading: CircleAvatar(
          radius: 28,
          backgroundColor: colors.primary,
          foregroundColor: colors.onPrimary,
          child: const Icon(Icons.person_outline),
        ),
        title: Text(
          profile.fullName,
          style: const TextStyle(fontWeight: FontWeight.bold),
        ),
        subtitle: Text(profile.email),
      ),
    );
  }
}

class _WorkDetails extends StatelessWidget {
  const _WorkDetails(this.profile);

  final Profile profile;

  @override
  Widget build(BuildContext context) {
    final schedule = profile.schedule;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _Label(Strings.organization),
            _Value(profile.organizationName),
            const SizedBox(height: 16),
            const _Label(Strings.workplaces),
            if (profile.workplaces.isEmpty) const _Value(Strings.noWorkplaces),
            for (final workplace in profile.workplaces) ...[
              _Value(workplace.name),
              Text(Strings.workplaceDetails(workplace)),
            ],
            const SizedBox(height: 16),
            const _Label(Strings.schedule),
            if (schedule == null)
              const _Value(Strings.noSchedule)
            else ...[
              _Value(Strings.shift(schedule)),
              Text(Strings.breakLength(schedule)),
            ],
          ],
        ),
      ),
    );
  }
}

class _Label extends StatelessWidget {
  const _Label(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Text(
    text,
    style: TextStyle(color: Theme.of(context).colorScheme.onSurfaceVariant),
  );
}

class _Value extends StatelessWidget {
  const _Value(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Text(
    text,
    style: Theme.of(
      context,
    ).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.bold),
  );
}
