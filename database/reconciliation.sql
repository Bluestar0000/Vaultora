SELECT a.account_id, a.balance,
       COALESCE(SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amount ELSE -t.amount END), 0) AS ledger_balance
FROM accounts a
LEFT JOIN transactions t ON t.account_id = a.account_id AND t.status = 'SUCCESS'
GROUP BY a.account_id, a.balance
HAVING a.balance <> COALESCE(SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amount ELSE -t.amount END), 0);