import 'dart:convert';

/// مصروف واحد — نفس حقول Expense في تطبيق الأندرويد.
class Expense {
  const Expense(this.title, this.amount);

  final String title;
  final double amount;

  String get formatted => '\$${amount.toStringAsFixed(2)}';
}

/// التقرير اللي تطبيق الأندرويد بينسخه على الحافظة (ReportJson.kt).
class Report {
  const Report({
    required this.username,
    required this.budget,
    required this.totalSpent,
    required this.remaining,
    required this.expenses,
  });

  final String username;
  final double budget;
  final double totalSpent;
  final double remaining;
  final List<Expense> expenses;

  /// Lab 08/09 — تحليل الـ JSON اللي جاي من الحافظة.
  /// بيرمي [FormatException] لو النص مش تقرير صالح.
  static Report fromJson(String raw) {
    final dynamic decoded = jsonDecode(raw);
    if (decoded is! Map<String, dynamic>) {
      throw const FormatException('Report must be a JSON object');
    }

    final Object? items = decoded['expenses'];
    if (items is! List<dynamic>) {
      throw const FormatException('Report is missing "expenses"');
    }

    return Report(
      username: (decoded['username'] as String?) ?? 'guest',
      budget: _toDouble(decoded['budget']),
      totalSpent: _toDouble(decoded['totalSpent']),
      remaining: _toDouble(decoded['remaining']),
      expenses: items.map<Expense>((dynamic item) {
        if (item is! Map<String, dynamic>) {
          throw const FormatException('Invalid expense item');
        }
        return Expense(
          (item['title'] as String?) ?? 'Untitled',
          _toDouble(item['amount']),
        );
      }).toList(),
    );
  }

  /// نسخة بدون مصروف معيّن — بعد الحذف بنعيد حساب الإجمالي والباقي.
  Report withoutExpense(Expense expense) {
    final List<Expense> updated = List<Expense>.of(expenses)..remove(expense);
    final double spent = updated.fold<double>(
      0,
      (double sum, Expense item) => sum + item.amount,
    );

    return Report(
      username: username,
      budget: budget,
      totalSpent: spent,
      remaining: budget - spent,
      expenses: updated,
    );
  }

  static double _toDouble(Object? value) =>
      value is num ? value.toDouble() : 0.0;
}
