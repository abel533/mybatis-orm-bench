# PG 单条写入复核（五个框架交替跑两轮）

| 场景 | 框架 | 第 1 轮中位数 | 第 2 轮中位数 |
|---|---|---|---|
| insertOne | mybatis-mapper | 83.7 µs | 88.5 µs |
| insertOne | mybatis-plus | 80.7 µs | 80.8 µs |
| insertOne | native | 82.5 µs | 69.0 µs |
| insertOne | tk-mapper | 107.9 µs | 80.3 µs |
| insertOne | xbatis | 71.7 µs | 66.9 µs |
| updateById | mybatis-mapper | 150.4 µs | 80.7 µs |
| updateById | mybatis-plus | 78.2 µs | 73.0 µs |
| updateById | native | 71.9 µs | 76.0 µs |
| updateById | tk-mapper | 102.3 µs | 83.5 µs |
| updateById | xbatis | 69.7 µs | 73.5 µs |
