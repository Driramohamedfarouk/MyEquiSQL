SELECT * FROM customer WHERE c_mktsegment = 'BUILDING'
INTERSECT
SELECT * FROM customer WHERE c_acctbal > 5000.00