CREATE TABLE region (
                        r_regionkey integer  NOT NULL,
                        r_name      integer NOT NULL,
                        r_comment   integer,
                        PRIMARY KEY (r_regionkey)
);

CREATE TABLE nation (
                        n_nationkey integer  NOT NULL,
                        n_name      integer NOT NULL,
                        n_regionkey integer  NOT NULL,
                        n_comment   integer,
                        PRIMARY KEY (n_nationkey)
--                         FOREIGN KEY (n_regionkey) REFERENCES region (r_regionkey) ON DELETE CASCADE
);

CREATE TABLE part (
                      p_partkey     integer        NOT NULL,
                      p_name        integer    NOT NULL,
                      p_mfgr        integer       NOT NULL,
                      p_brand       integer       NOT NULL,
                      p_type        integer    NOT NULL,
                      p_size        integer        NOT NULL,
                      p_container   integer       NOT NULL,
                      p_retailprice integer NOT NULL,
                      p_comment     integer    NOT NULL,
                      PRIMARY KEY (p_partkey)
);

CREATE TABLE supplier (
                          s_suppkey   integer        NOT NULL,
                          s_name      integer       NOT NULL,
                          s_address   integer    NOT NULL,
                          s_nationkey integer        NOT NULL,
                          s_phone     integer        NOT NULL,
                          s_acctbal   integer   NOT NULL,
                          s_comment   integer   NOT NULL,
                          PRIMARY KEY (s_suppkey)
--                           FOREIGN KEY (s_nationkey) REFERENCES nation (n_nationkey) ON DELETE CASCADE
);

CREATE TABLE partsupp (
                          ps_partkey    integer        NOT NULL,
                          ps_suppkey    integer        NOT NULL,
                          ps_availqty   integer        NOT NULL,
                          ps_supplycost integer NOT NULL,
                          ps_comment    integer   NOT NULL,
                          PRIMARY KEY (ps_partkey, ps_suppkey)
--                           FOREIGN KEY (ps_partkey) REFERENCES part (p_partkey) ON DELETE CASCADE,
--                           FOREIGN KEY (ps_suppkey) REFERENCES supplier (s_suppkey) ON DELETE CASCADE
);

CREATE TABLE customer (
                          c_custkey    integer        NOT NULL,
                          c_name       integer    NOT NULL,
                          c_address    integer    NOT NULL,
                          c_nationkey  integer        NOT NULL,
                          c_phone      integer       NOT NULL,
                          c_acctbal    integer NOT NULL,
                          c_mktsegment integer       NOT NULL,
                          c_comment    integer   NOT NULL,
                          PRIMARY KEY (c_custkey)
--                           FOREIGN KEY (c_nationkey) REFERENCES nation (n_nationkey) ON DELETE CASCADE
);

CREATE TABLE orders (
                        o_orderkey      integer        NOT NULL,
                        o_custkey       integer        NOT NULL,
                        o_orderstatus   integer        NOT NULL,
                        o_totalprice    integer NOT NULL,
                        o_orderdate     integer           NOT NULL,
                        o_orderpriority integer       NOT NULL,
                        o_clerk         integer       NOT NULL,
                        o_shippriority  integer        NOT NULL,
                        o_comment       integer    NOT NULL,
                        PRIMARY KEY (o_orderkey)
--                         FOREIGN KEY (o_custkey) REFERENCES customer (c_custkey) ON DELETE CASCADE
);

CREATE TABLE lineitem (
                          l_orderkey      integer        NOT NULL,
                          l_partkey       integer        NOT NULL,
                          l_suppkey       integer        NOT NULL,
                          l_linenumber    integer        NOT NULL,
                          l_quantity      integer NOT NULL,
                          l_extendedprice integer NOT NULL,
                          l_discount      integer NOT NULL,
                          l_tax           integer NOT NULL,
                          l_returnflag    integer        NOT NULL,
                          l_linestatus    integer        NOT NULL,
                          l_shipdate      integer           NOT NULL,
                          l_commitdate    integer           NOT NULL,
                          l_receiptdate   integer           NOT NULL,
                          l_shipinstruct  integer       NOT NULL,
                          l_shipmode      integer       NOT NULL,
                          l_comment       integer    NOT NULL,
                          PRIMARY KEY (l_orderkey, l_linenumber)
--                           FOREIGN KEY (l_orderkey) REFERENCES orders (o_orderkey) ON DELETE CASCADE,
--                           FOREIGN KEY (l_partkey, l_suppkey) REFERENCES partsupp (ps_partkey, ps_suppkey) ON DELETE CASCADE
);