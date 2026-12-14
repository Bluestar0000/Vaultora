-- Running balance per account
SELECT account_id, transaction_id, created_at, direction, amount,
       SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END)
           OVER (PARTITION BY account_id ORDER BY created_at, transaction_id) AS running_balance
FROM transactions
WHERE status = 'SUCCESS'
ORDER BY account_id, created_at, transaction_id;

-- Monthly interest report
SELECT a.account_number, c.full_name, ip.period_month, ip.amount AS interest_earned
FROM interest_postings ip
JOIN accounts a  ON a.account_id  = ip.account_id
JOIN customers c ON c.customer_id = a.customer_id
WHERE ip.period_month = DATE '2026-11-01'      -- change the month
ORDER BY ip.amount DESC;

-- Interest paid per month for all accounts
SELECT period_month, COUNT(*) AS accounts_paid, SUM(amount) AS total_interest
FROM interest_postings
GROUP BY period_month
ORDER BY period_month DESC;

-- Top 5 accounts by number of transactions in a period
SELECT a.account_number, COUNT(*) AS transactions, SUM(t.amount) AS total_amount
FROM transactions t
JOIN accounts a ON a.account_id = t.account_id
WHERE t.status = 'SUCCESS'
  AND t.created_at >= TIMESTAMPTZ '2026-11-01 00:00:00+05:30'
  AND t.created_at <  TIMESTAMPTZ '2026-12-01 00:00:00+05:30'
GROUP BY a.account_number
ORDER BY transactions DESC, total_amount DESC
LIMIT 5;

-- Active but no transaction in 90 days
SELECT a.account_number, a.balance, MAX(t.created_at) AS last_activity
FROM accounts a
LEFT JOIN transactions t ON t.account_id = a.account_id AND t.status = 'SUCCESS'
WHERE a.status = 'ACTIVE'
GROUP BY a.account_number, a.balance
HAVING MAX(t.created_at) IS NULL OR MAX(t.created_at) < NOW() - INTERVAL '90 days'
ORDER BY last_activity NULLS FIRST;

-- Customers with more than one account
SELECT c.customer_id, c.full_name, COUNT(*) AS accounts
FROM customers c
JOIN accounts a ON a.customer_id = c.customer_id
GROUP BY c.customer_id, c.full_name
HAVING COUNT(*) > 1
ORDER BY accounts DESC;

-- Monthly debit and credit totals
SELECT date_trunc('month', created_at AT TIME ZONE 'Asia/Kolkata')::date AS month,
       SUM(amount) FILTER (WHERE direction = 'DEBIT')  AS total_debits,
       SUM(amount) FILTER (WHERE direction = 'CREDIT') AS total_credits
FROM transactions
WHERE status = 'SUCCESS'
GROUP BY 1
ORDER BY 1 DESC;