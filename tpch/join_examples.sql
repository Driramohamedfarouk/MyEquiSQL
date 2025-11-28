SELECT DISTINCT c.c_name FROM customer c JOIN orders o ON c.c_custkey = o.o_custkey;
SELECT c.c_name FROM customer c WHERE c.c_custkey IN (SELECT o.o_custkey FROM orders);
