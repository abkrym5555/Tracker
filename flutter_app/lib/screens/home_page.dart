import 'package:flutter/services.dart';
import 'package:fluttertoast/fluttertoast.dart';
import 'package:material_ui/material_ui.dart';

import '../models/expense.dart';
import 'detail_screen.dart';

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final TextEditingController _searchController = TextEditingController();

  Report? _report;
  String _query = '';

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  /// Lab 09 — fluttertoast
  void _showToast(String message) {
    Fluttertoast.showToast(
      msg: message,
      toastLength: Toast.LENGTH_SHORT,
      gravity: ToastGravity.BOTTOM,
      timeInSecForIosWeb: 1,
    );
  }

  /// Lab 09 — Clipboard: بياخد التقرير اللي اتنسخ من تطبيق الأندرويد.
  Future<void> _pasteReport() async {
    final ClipboardData? data = await Clipboard.getData(Clipboard.kTextPlain);
    final String? raw = data?.text?.trim();

    if (raw == null || raw.isEmpty) {
      _showToast('Clipboard is empty — copy the report from the Android app');
      return;
    }

    try {
      final Report report = Report.fromJson(raw);
      setState(() {
        _report = report;
        _query = '';
        _searchController.clear();
      });
      _showToast('Loaded ${report.expenses.length} expenses');
    } on FormatException {
      _showToast('Invalid report — copy it again from the Android app');
    }
  }

  /// Lab 08 — setState يعيد بناء الواجهة بعد تغيير الحالة.
  void _deleteExpense(Expense expense) {
    final Report? report = _report;
    if (report == null) return;

    setState(() {
      _report = report.withoutExpense(expense);
    });
    _showToast('Deleted ${expense.title}');
  }

  /// Lab 09 — Navigator.push
  void _openDetail(Expense expense) {
    Navigator.push(
      context,
      MaterialPageRoute<void>(
        builder: (BuildContext context) => DetailScreen(expense: expense),
      ),
    );
  }

  List<Expense> get _filtered {
    final List<Expense> all = _report?.expenses ?? <Expense>[];
    final String query = _query.trim().toLowerCase();
    if (query.isEmpty) return all;
    return all
        .where((Expense expense) => expense.title.toLowerCase().contains(query))
        .toList();
  }

  @override
  Widget build(BuildContext context) {
    final Report? report = _report;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Expense Report'),
      ),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          children: <Widget>[
            SizedBox(
              width: double.infinity,
              child: ElevatedButton.icon(
                onPressed: _pasteReport,
                icon: const Icon(Icons.content_paste),
                label: const Text('Paste report'),
              ),
            ),
            const SizedBox(height: 12),
            if (report != null) ...<Widget>[
              _SummaryCard(report: report),
              const SizedBox(height: 12),
              TextField(
                controller: _searchController,
                decoration: const InputDecoration(
                  labelText: 'Search expenses',
                  prefixIcon: Icon(Icons.search),
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                onChanged: (String value) => setState(() => _query = value),
              ),
              const SizedBox(height: 12),
              Expanded(child: _buildList()),
            ] else
              Expanded(
                child: Center(
                  child: Text(
                    'Copy the report from the Android app\n(Copy report), then tap Paste report.',
                    textAlign: TextAlign.center,
                    style: Theme.of(context).textTheme.bodyMedium,
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }

  Widget _buildList() {
    final List<Expense> items = _filtered;
    if (items.isEmpty) {
      return const Center(child: Text('No matching expenses'));
    }

    // Lab 09 — ListView.builder (lazy)
    return ListView.builder(
      itemCount: items.length,
      itemBuilder: (BuildContext context, int index) {
        final Expense expense = items[index];
        return Card(
          margin: const EdgeInsets.symmetric(vertical: 4),
          child: ListTile(
            leading: const CircleAvatar(
              child: Icon(Icons.receipt_long_outlined),
            ),
            title: Text(expense.title),
            subtitle: Text(expense.formatted),
            trailing: IconButton(
              icon: const Icon(Icons.delete_outline, color: Colors.red),
              tooltip: 'Delete',
              onPressed: () => _deleteExpense(expense),
            ),
            onTap: () => _openDetail(expense),
          ),
        );
      },
    );
  }
}

class _SummaryCard extends StatelessWidget {
  const _SummaryCard({required this.report});

  final Report report;

  @override
  Widget build(BuildContext context) {
    final double fraction = report.budget > 0
        ? (report.totalSpent / report.budget).clamp(0.0, 1.0).toDouble()
        : 0.0;

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            Text(
              '${report.username}\'s report',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 8),
            Row(
              children: <Widget>[
                Expanded(
                  child: _Metric(
                    label: 'Budget',
                    value: '\$${report.budget.toStringAsFixed(2)}',
                  ),
                ),
                Expanded(
                  child: _Metric(
                    label: 'Spent',
                    value: '\$${report.totalSpent.toStringAsFixed(2)}',
                  ),
                ),
                Expanded(
                  child: _Metric(
                    label: 'Remaining',
                    value: '\$${report.remaining.toStringAsFixed(2)}',
                  ),
                ),
              ],
            ),
            const SizedBox(height: 10),
            LinearProgressIndicator(value: fraction),
          ],
        ),
      ),
    );
  }
}

class _Metric extends StatelessWidget {
  const _Metric({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        Text(label, style: Theme.of(context).textTheme.labelSmall),
        Text(value, style: Theme.of(context).textTheme.titleSmall),
      ],
    );
  }
}
