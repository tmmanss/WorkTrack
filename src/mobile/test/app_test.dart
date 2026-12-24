import 'package:flutter_test/flutter_test.dart';
import 'package:worktrack_mobile/main.dart';

void main() {
  testWidgets('app starts and shows the WorkTrack title', (tester) async {
    await tester.pumpWidget(const WorkTrackApp());

    expect(find.text('WorkTrack'), findsOneWidget);
  });
}
