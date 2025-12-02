select * from orders where o_orderkey IN ( select l_orderkey from lineitem where l_orderkey > 30)
                       AND o_orderkey IN ( select l_orderkey from lineitem where l_orderkey < 30)
