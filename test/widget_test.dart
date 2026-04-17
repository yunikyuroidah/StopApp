import 'package:flutter_test/flutter_test.dart';

import 'package:stop_app_fix/main.dart';

void main() {
  testWidgets('renders Stop Sosmed home', (WidgetTester tester) async {
    await tester.pumpWidget(const StopSosmedApp());
    expect(find.text('Stop Sosmed'), findsOneWidget);
  });
}
