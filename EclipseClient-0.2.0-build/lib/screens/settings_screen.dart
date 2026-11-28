import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../app_state.dart';
import '../theme/app_theme.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final state = context.watch<AppState>();

    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 16, 20, 32),
      children: [
        const Text(
          'Configurações',
          style: TextStyle(fontSize: 24, fontWeight: FontWeight.w900),
        ),
        const SizedBox(height: 4),
        const Text(
          'Preferências do launcher (valores locais de demonstração).',
          style: TextStyle(color: AppColors.muted, fontSize: 13),
        ),
        const SizedBox(height: 22),

        _Group(title: 'Geral', children: [
          SwitchListTile(
            value: state.showExperimental,
            onChanged: state.setShowExperimental,
            title: const Text('Recursos experimentais'),
            subtitle: const Text('Mostra opções em desenvolvimento', style: TextStyle(fontSize: 12)),
            secondary: const Icon(Icons.science_outlined, color: AppColors.accent),
          ),
          SwitchListTile(
            value: state.keepLauncherOpen,
            onChanged: state.setKeepLauncherOpen,
            title: const Text('Manter launcher aberto'),
            subtitle: const Text('Não fechar após iniciar o jogo', style: TextStyle(fontSize: 12)),
            secondary: const Icon(Icons.open_in_new_rounded, color: AppColors.accent),
          ),
          SwitchListTile(
            value: state.closeAfterLaunch,
            onChanged: state.setCloseAfterLaunch,
            title: const Text('Fechar após lançar'),
            subtitle: const Text('Fecha o launcher quando o jogo inicia', style: TextStyle(fontSize: 12)),
            secondary: const Icon(Icons.exit_to_app_rounded, color: AppColors.accent),
          ),
        ]),

        const SizedBox(height: 16),
        _Group(title: 'Java & Memória', children: [
          ListTile(
            leading: const Icon(Icons.memory_rounded, color: AppColors.accent),
            title: const Text('Memória alocada'),
            subtitle: Text('${state.allocatedRamMb} MB', style: const TextStyle(color: AppColors.muted)),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Column(
              children: [
                Slider(
                  value: state.allocatedRamMb.toDouble(),
                  min: 1024,
                  max: 16384,
                  divisions: 15,
                  label: '${state.allocatedRamMb} MB',
                  activeColor: AppColors.accent,
                  onChanged: (v) => state.setAllocatedRam(v.round()),
                ),
                const Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text('1 GB', style: TextStyle(color: AppColors.muted, fontSize: 11)),
                    Text('16 GB', style: TextStyle(color: AppColors.muted, fontSize: 11)),
                  ],
                ),
                const SizedBox(height: 8),
              ],
            ),
          ),
          ListTile(
            leading: const Icon(Icons.coffee_rounded, color: AppColors.accent),
            title: const Text('Java Runtime'),
            subtitle: Text(state.javaPath, style: const TextStyle(color: AppColors.muted, fontSize: 12)),
            trailing: const Icon(Icons.chevron_right, color: AppColors.muted),
            onTap: () {
              ScaffoldMessenger.of(context).showSnackBar(
                const SnackBar(content: Text('Detecção de Java será implementada com o runtime.')),
              );
            },
          ),
        ]),

        const SizedBox(height: 16),
        _Group(title: 'Sobre', children: [
          const ListTile(
            leading: Icon(Icons.info_outline_rounded, color: AppColors.accent),
            title: Text('Eclipse Client'),
            subtitle: Text('Versão 0.2.0 • Protótipo de interface', style: TextStyle(fontSize: 12)),
          ),
          ListTile(
            leading: const Icon(Icons.code_rounded, color: AppColors.accent),
            title: const Text('Arquitetura'),
            subtitle: const Text('Flutter + núcleo desktop (Prism-derived) + adaptador Android', style: TextStyle(fontSize: 12)),
            onTap: () {},
          ),
          const ListTile(
            leading: Icon(Icons.gavel_rounded, color: AppColors.accent),
            title: Text('Licença'),
            subtitle: Text(
              'Projeto independente. Integração futura com código GPL-3.0-only do Prism deve respeitar a licença e avisos.',
              style: TextStyle(fontSize: 12),
            ),
          ),
        ]),

        if (state.showExperimental) ...[
          const SizedBox(height: 16),
          _Group(title: 'Experimental', children: [
            ListTile(
              leading: const Icon(Icons.bug_report_outlined, color: AppColors.warning),
              title: const Text('Logs detalhados'),
              subtitle: const Text('Em breve', style: TextStyle(fontSize: 12)),
              trailing: Switch(value: false, onChanged: (_) {}),
            ),
            ListTile(
              leading: const Icon(Icons.cloud_download_outlined, color: AppColors.warning),
              title: const Text('Catálogo de mods (Modrinth)'),
              subtitle: const Text('Placeholder para integração futura', style: TextStyle(fontSize: 12)),
              onTap: () {
                ScaffoldMessenger.of(context).showSnackBar(
                  const SnackBar(content: Text('Integração Modrinth planejada.')),
                );
              },
            ),
          ]),
        ],
      ],
    );
  }
}

class _Group extends StatelessWidget {
  final String title;
  final List<Widget> children;

  const _Group({required this.title, required this.children});

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: const EdgeInsets.only(left: 4, bottom: 8),
          child: Text(
            title.toUpperCase(),
            style: const TextStyle(
              color: AppColors.muted,
              fontSize: 11,
              fontWeight: FontWeight.w800,
              letterSpacing: 1.2,
            ),
          ),
        ),
        Card(
          clipBehavior: Clip.antiAlias,
          child: Column(children: children),
        ),
      ],
    );
  }
}
