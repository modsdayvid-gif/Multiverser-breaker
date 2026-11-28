enum AccountType { microsoft, offline }

class Account {
  final String id;
  String name;
  AccountType type;
  bool isActive;

  Account({
    required this.id,
    required this.name,
    required this.type,
    this.isActive = false,
  });

  String get typeLabel => type == AccountType.microsoft ? 'Microsoft' : 'Offline';
}
