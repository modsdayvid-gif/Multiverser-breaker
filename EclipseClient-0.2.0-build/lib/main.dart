import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import 'app_state.dart';
import 'screens/accounts_screen.dart';
import 'screens/home_screen.dart';
import 'screens/instances_screen.dart';
import 'screens/settings_screen.dart';
import 'theme/app_theme.dart';
import 'widgets/sidebar.dart';
import 'widgets/top_bar.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(
    statusBarColor: Colors.transparent,
    statusBarIconBrightness: Brightness.light,
  ));
  runApp(
    ChangeNotifierProvider(
      create: (_) => AppState(),
      child: const EclipseClientApp(),
    ),
  );
}

class EclipseClientApp extends StatelessWidget {
  const EclipseClientApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Eclipse Client',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.dark,
      home: const LauncherShell(),
    );
  }
}

class LauncherShell extends StatelessWidget {
  const LauncherShell({super.key});

  static const _titles = ['Início', 'Instâncias', 'Contas', 'Configurações'];

  @override
  Widget build(BuildContext context) {
    final state = context.watch<AppState>();
    final wide = MediaQuery.sizeOf(context).width >= 780;

    return Scaffold(
      body: SafeArea(
        child: Row(
          children: [
            if (wide) const AppSidebar(),
            Expanded(
              child: Column(
                children: [
                  TopBar(
                    showBrand: !wide,
                    title: _titles[state.currentPage],
                  ),
                  Expanded(
                    child: AnimatedSwitcher(
                      duration: const Duration(milliseconds: 200),
                      switchInCurve: Curves.easeOut,
                      switchOutCurve: Curves.easeIn,
                      child: KeyedSubtree(
                        key: ValueKey(state.currentPage),
                        child: _page(state.currentPage),
                      ),
                    ),
                  ),
                  if (!wide) const MobileBottomNav(),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _page(int index) {
    switch (index) {
      case 1:
        return const InstancesScreen();
      case 2:
        return const AccountsScreen();
      case 3:
        return const SettingsScreen();
      default:
        return const HomeScreen();
    }
  }
}
