# nginx CVE 补丁（针对 OpenResty 1.29.2.5）

基础镜像固定在 `openresty/openresty:1.29.2.5-alpine`，原因写在上一级 `Dockerfile` 头部。
1.29.x 分支已停止 backport，后续 nginx 安全修复不会再由上游提供，所以本目录存放我们自行回补的补丁。

## 判定原则

**只对本项目配置下真实可达的 CVE 打补丁。** 判定依据两条：

1. nginx 官方 security advisories 里该 CVE 的 Vulnerable 区间**包含 1.29.2**；
2. 本项目 `nginx.conf` / `default.http.conf.template` / `default.https.conf.template` 里
   确实启用了受影响模块所需的**前置条件**。

两条缺一，就不打。理由：每多一条补丁就多一份和上游分叉的成本，而这个分叉要在每次基础镜像变动时重新验证。

## 现状：从 1.29.2 到今天的全量审计

**先纠正一个容易误判的事实**：`openresty/openresty:1.29.2.5-alpine` 的发布日期是 2026-05-25，
但它内部的 nginx 内核是 **1.29.2（2025-10-07）**。所以要统计的不是 5 月到 11 月，
而是 2025-10 到 2026-11 这一年多里 nginx 修了什么，再减去 OpenResty 自己 backport 过的。

基线：nginx 1.29.2 = 2025-10-07；OpenResty 1.29.2.5 = 2026-05-25（backport 到 nginx 1.31.1 为止的修复）。

### 一、OpenResty 已经替我们回补的（无需处理，共 13 条）

| nginx 修复版本 | 日期 | CVE | OpenResty 回补于 |
|---|---|---|---|
| 1.29.5 | 2026-02-04 | CVE-2026-1642（SSL upstream injection） | 1.29.2.3 |
| 1.29.7 | 2026-03-24 | CVE-2026-27654（dav 溢出）、27784 / 32647（mp4 溢出）、27651（CRAM-MD5 空指针）、28753（auth_http 注入）、28755（stream OCSP 绕过） | 1.29.2.3 |
| 1.31.0 | 2026-05-13 | CVE-2026-42945（rewrite 堆溢出，CVSS 9.2）、42946（scgi/uwsgi 越界读）、42934（charset 越界读）、40460（HTTP/3 地址伪造）、40701（OCSP resolver UAF） | 1.29.2.4 |
| 1.31.1 | 2026-05-22 | CVE-2026-9256（rewrite 缓冲区溢出） | 1.29.2.5 |

### 二、1.29.2 受影响且上游**没有**回补的（共 11 条，逐条判定）

| nginx 修复版本 | 日期 | CVE | 严重度 | 本项目是否可达 | 处理 |
|---|---|---|---|---|---|
| 1.29.8 | 2026-04-07 | **CVE-2026-49975**（HTTP/2 Bomb，官方 changelog 记为 Feature，见下节） | major（社区评级） | **是**：HTTPS 模板 `http2 on`，真实域名部署默认生效 | **已打补丁**（max_headers） |
| 1.31.2 | 2026-06-17 | CVE-2026-42055 | medium | 否：无 `grpc_pass`、无 `proxy_protocol` | 不打 |
| 1.31.2 | 2026-06-17 | CVE-2026-48142 | low | 否：无 `charset_map`（修复只是该指令的配置期校验） | 不打 |
| 1.31.3 | 2026-07-15 | **CVE-2026-42533** | **major** | 当前配置已规避：正则 `map` 存在，但相关数字捕获先由 `set` 保存，未在同一表达式中先引用捕获再触发 map | 不打，保留配置级规避 |
| 1.31.3 | 2026-07-15 | CVE-2026-56434 | medium | 否：`ssi on` **0** 处 | 不打 |
| 1.31.3 | 2026-07-15 | CVE-2026-60005 | medium | 否：`slice` 指令 **0** 处 | 不打 |
| 1.31.6 | 2026-09-15 | CVE-2026-90439 | medium | 否，见下节 | 不适用 |
| 1.31.7 | 2026-10-14 | CVE-2026-15176 | medium | 否：16 个 alias location，**0** 个同时含 rewrite | 不打 |
| 1.31.7 | 2026-10-14 | **CVE-2026-95101** | medium | **是**：HTTPS 模板 `http3 on` | **已打补丁** |
| 1.31.7 | 2026-10-14 | CVE-2026-97629 | medium | 否：`ssl_session_tickets off` 已显式关闭 | 不打 |
| 1.31.7 | 2026-10-14 | CVE-2026-97205 | medium | 否：`aio` 指令 **0** 处 | 不打 |

### 三、1.29.2 根本不在影响区间的（3 条，此前故障报告误列入）

| CVE | 实际影响范围 | 为什么 1.29.2 不受影响 |
|---|---|---|
| CVE-2026-93479 | 1.30.0–1.30.5、1.31.2–1.31.6 | 1.29.2 早于引入该功能的 1.30.0 |
| CVE-2026-42530 | 1.31.0–1.31.1 | 1.29.2 没有对应代码 |
| CVE-2026-42926 | 1.29.4–1.30.0 | 1.29.2 早于 1.29.4 |

### 四、2026-11-18 批次（10 条，nginx.org 公告；修复于 1.31.9 / 1.30.7）

披露 2026-11-18，补丁 release 2026-11-19。生成本目录补丁时 nginx.org 下载页仍是 1.31.8 / 1.30.6，
diff 取自 GitHub nginx/nginx master 上 nginx-1.31.9-RELEASE（c2c44702）所含的修复 commit。
1.29.x 已停 backport，本批次逐条判定：

> **清单来源规矩（2026-11-19 补正）**：本表第一版只列了 5 条，来源是 Xint.io 的 NGINX2Root 文章，
> 而那一篇只覆盖 RCE 链上的 5 条。nginx.org 的 security advisories 页对 1.31.9 / 1.30.7 明确列了
> **10 条**，其中 TLS 1.3 请求体死循环（118899，major）和 alias + try_files 越界（125283）在本项目
> 可达，漏审后由 v5.2.22 补上。**以后漏洞清单只以 nginx.org 公告页为准**，第三方文章只能当线索，
> 不能当清单；每次按公告页把「同版本修复的全部条目」逐条过一遍再判可达性。

| CVE | 触发前置 | 本项目可达性 | 处理 |
|---|---|---|---|
| **CVE-2026-123007**（HTTP/2 send_window 回绕成负、堆 OOB，CVSS 4.0 9.2） | `http2 on` | **是**：default.https.conf:155 | **已打补丁** |
| **CVE-2026-123633**（HTTP/2 连接复用列表 UAF） | `http2 on` + 反代 + worker 空闲连接少 | **是**：HTTPS 模板 + 全量 proxy_pass 到 poetize-java，`worker_connections 1024` | **已打补丁** |
| **CVE-2026-121810**（QUIC 主流被当可复用连接回收 UAF） | http3/quic + 反代 | **是**：default.https.conf:154 `listen 443 quic`、158 `http3 on` | **已打补丁** |
| **CVE-2026-118899**（TLS 1.3 读请求体死循环，worker 停止收发，CVSS 4.0 8.7） | `listen ... ssl` + `ssl_protocols` 含 TLSv1.3 + 接受请求体 | **是**：两套模板均 `ssl_protocols TLSv1.2 TLSv1.3`（default.https.conf:525），`/api/` 有大量带 body 的 POST；单连接未认证即可打挂一个 worker | **已打补丁（v5.2.22）** |
| **CVE-2026-125283**（`try_files` + `alias` 下脚本产出短于预估长度，整数下溢致缓冲区越界，6.9） | `try_files` + `alias` + 脚本（变量 / 正则捕获）产出字符串短于预估 | **按可达处理**：`/admin`、`/assets/`、`/im/static/`、`/static` 四处是 `alias` + `try_files`，`/static/articleFile/*` 是 `alias` + `$1` 捕获。四处 try_files 参数目前都是 `$uri`（长度精确，理论上不易触发），但 `/admin` 那条混排了字面量与变量；这类"长度预估偏大"的写法在模板里随处可见，单行修复零成本，直接打 | **已打补丁（v5.2.22）** |
| CVE-2026-123634（resolver 非当前 resolve 被提前终结 UAF） | 请求派生主机变量的 proxy_pass + resolver + 子请求 | 否：proxy_pass 主机全部固定 upstream；变量仅在 URI（`$indexnow_key`）；upstream server 无 `resolve` 参数；mirror / ssi / auth_request / addition 指令 0 | 不打 |
| CVE-2026-113425（mail auth_http 处理期连接池化 UAF） | mail 块 `proxy on` + `auth_http` | 否：mail 块 0；configure 已 `--without-mail_pop3/imap/smtp` | 不打 |
| CVE-2026-120993（PROXY protocol v2 + 动态证书空指针，6.9） | `proxy_protocol` + 动态加载证书 | 否：受影响范围只有 1.31.4–1.31.8，1.29.2 不在其中 | 不需 |
| CVE-2026-123640（stream ssl_preread 校验不足，6.9） | `stream` 块 + `ssl_preread on` | 否：无 stream 块（`--with-stream_ssl_preread_module` 编进了镜像，但没有 stream 配置） | 不打 |
| CVE-2026-120967（stream 客户端证书验证绕过，6.3） | `stream` 块 + `ssl_verify_client` + 多 SNI 虚拟主机 | 否：无 stream 块，也未启用客户端证书校验 | 不打 |

`resolver 127.0.0.11`（nginx.conf:88）存在，但没有任何请求派生名字喂入它，不构成 123634 前置。
配置若新增变量主机 proxy_pass、mirror / ssi / auth_request / addition 指令、mail 块、`stream` 块，
或把 `try_files` 与带正则捕获的 `alias` 放到同一 location，须重判 123634 / 123640 / 120967 / 125283；
未采用的上游 diff 存档在仓库根 `nginx2root-patches/upstream-1.31.9/`，重做版在同目录 `rebased-1.29.2/`。

补丁 ↔ 上游 commit ↔ 分叉评估（规矩 3 要求分叉文件单独评估）：

| 补丁文件 | 上游 commit | 1.29.2 分叉评估 |
|---|---|---|
| CVE-2026-123007-http2-window-update.patch | e27f5fa84fe6 | 分叉：v2.h 结构体上下文与 filter 两处 hunk 在 1.29.2 上需 fuzz1。已重生成 1.29.2 精确 diff（应用零 fuzz）。落点核对：`send_queued` 紧邻 `send_window`；三处记账分别在 send_chain 入队、data_frame_handler 实发、filter_cleanup 清理 |
| CVE-2026-123633-http2-reusable.patch | 2df48a501d0f | 分叉：create_stream 上下文需 fuzz2。已重生成精确 diff。落点在 `h2c->processing++` 之后、读定时器删除之前 |
| CVE-2026-121810-quic-reuse.patch | b5252dae1ca0 | 上下文逐字节一致，零 fuzz |
| CVE-2026-118899-tls13-request-body-loop.patch | 2b129b9363 | 上下文一致（仅行偏移 +2），零 fuzz。落点：`n = NGX_AGAIN` 初始化放在 `flush = 1` 之后；判据改成 `n == NGX_AGAIN \|\| !c->read->ready \|\| rb->rest == 0`，避免 SSL 的 `c->read->ready` 仍置位但 recv 返回 `NGX_AGAIN`（SSL_ERROR_WANT_WRITE）时空转 |
| CVE-2026-125283-try-files-alias-overflow.patch | d1ffe6fa89 | 上下文一致（仅行偏移），零 fuzz。落点：在 `path.len = e.pos - path.data` 之前重算 `len = e.pos - name + 1`；`len` 原是 lengths 脚本的**预估**长度，脚本实际产出更短时 `ngx_memmove(name, name + alias, len - alias)` 会下溢越界 |

验证（2026-11-19，本机 Windows，GNU patch）：

- 五条采用补丁 + 存量 49975 / 95101 按 Dockerfile 的文件名序，在 bundle/nginx-1.29.2 上
  `patch -p1 -F0 --no-backup-if-mismatch` 全部 exit 0；49975 仅行偏移（+2/+10/-1/-6），无 fuzz。
- 118899 / 125283 两条在全新 1.29.2 副本上 `-F0` 应用后，被改文件与目标副本逐字节相同。
- 单独回验：nginx2root 全 7 条 diff（含未采用的 123634 / 113425）在全新副本 `git apply` 全部干净，
  6 个被改文件归一化行尾后 SHA256 与基准树逐一相同。
- ABI：123007 往 `ngx_http_v2_connection_s` 插入 `send_queued`，是 v2 内部结构，不动
  `ngx_http_request_t`；118899 / 125283 只改单文件函数体，不新增外部符号。brotli 编译阶段按
  Dockerfile 既有逻辑应用同一份 `patches/*.patch`，布局一致。
- 容器内编译与冒烟（2026-11-19，本机 Docker Desktop / WSL2，普通增量构建 3m46s）：
  `nginx-patch` 阶段的产物时间戳为构建当日 04:11，说明 nginx 确实按新补丁重编，不是命中缓存；
  `openresty -t` 对 http / https 两套模板均 `test is successful`（需 `--add-host poetize-java:127.0.0.1`，
  否则 upstream 解析失败，与补丁无关）；冒烟结果为 `/` 200、未知路径 404、`/server.key` 403、
  缺失静态资源 404；`Accept-Encoding: br` 请求 `/assets/app.js` 返回 `Content-Encoding: br` 与
  `application/javascript`，证明 11-13 缓存的 brotli filter / static 两个 `.so` 与新二进制 ABI 兼容
  （两个补丁只改函数体，不新增符号、不动结构体布局）；POST 200KB body 到 `/api/` 在 14ms 内返回 502，
  请求体读取路径无卡死；error.log 只有 Redis 与 upstream 的连接拒绝，无 Lua 报错、无 worker 异常退出。

同批披露还有一个 Linux 内核 SCTP UAF / double-free（4.15 引入，暂无 CVE 编号），可与上述任一
nginx 漏洞链式提权到宿主机 root，含 Docker 逃逸演示。不在 nginx 补丁范围：宿主机执行
`echo 'install sctp /bin/false' > /etc/modprobe.d/disable-sctp.conf`，已加载需 rmmod 或重启；
容器共享宿主机内核，容器内禁模块无效。

### 五、2026-12-09 批次（1.31.10 + 1.31.11）

1.31.10（2026-11-23）1 条、1.31.11（2026-12-09）6 条，advisories 的 Vulnerable 区间都覆盖 1.29.2，
1.29.x 已停 backport，本批次逐条判定。清单来源沿用上一批的教训：**advisories 全量 + CHANGES 全量**
（1.31.11 另有 5 条 Bugfix 与 HTTP/3、resolver 改进），不采用第三方文章。上游 diff 取自
nginx/nginx 的 `release-1.31.9...release-1.31.11`（30 个提交），存档在仓库根 `nginx-1.31.11-patches/`。

| CVE | 触发前置 | 本项目可达性 | 处理 |
|---|---|---|---|
| **CVE-2026-141128**（TLS 1.3 keepalive 连接段错误，1.13.0–1.31.10） | `listen ... ssl` + `ssl_protocols` 含 TLSv1.3 + 连接转入 HTTP keepalive 时仍有挂起的 WANT_WRITE | **是**：两套模板 `ssl_protocols TLSv1.2 TLSv1.3`（default.https.conf:525），客户端 `keepalive_timeout 65`（nginx.conf:193）/ `60s`（模板:42）；单连接未认证即可打挂一个 worker | **已打补丁** |
| CVE-2026-137663（丢弃请求体期间创建子请求 UAF，0.8.21–1.31.10） | 需要能创建子请求的模块：ssi / addition / auth_request / mirror / `ngx.location.capture` | 否：这些指令与 `ngx.location.capture` 均为 0；`error_page` 是内部重定向，不建子请求 | 不打 |
| CVE-2026-141132（`underscores_in_headers` + FastCGI/SCGI/uwsgi 缓冲区溢出，1.23.0–1.31.10） | `underscores_in_headers on` 且代理到 fastcgi/scgi/uwsgi 后端 | 否：三类后端指令 0，且未开启 `underscores_in_headers`（默认 off） | 不打 |
| CVE-2026-141133（`$document_root` 泄露未初始化内存，0.7.44–1.31.10） | `root`/`alias` 用可能含空字符的变量，且把 `$document_root` 输出给客户端 | 否：全仓无 `$document_root`；唯一的变量 alias（`/static/articleFile/$article_file_path`）前缀是字面量，值来自 URI 捕获（URI 里的空字符会被 nginx 直接拒绝） | 不打 |
| CVE-2026-141135（HTTP/3 + OCSP stapling / `ssl_ocsp` UAF，1.25.0–1.31.10） | `http3 on` 且启用 `ssl_stapling` 或 `ssl_ocsp` | 否：两处显式 `ssl_stapling off`（default.https.conf:25/549），无 `ssl_ocsp`、无 `ssl_verify_client` | 不打 |
| CVE-2026-141138（mp4 截断 atom 堆溢出，1.21.4–1.31.10） | `mp4` 指令（`ngx_http_mp4()` 只做一件事：把 `clcf->handler` 换成 `ngx_http_mp4_handler`，没有它就走默认静态 handler，moov atom 不会被解析） | **当前不可达**：模板只有 `location ~* \.mp4$ { add_header Content-Type video/mp4; }`，没有 `mp4;` 指令；全仓（含 `.history` 快照与文档）也搜不到该指令。但**资源面真实存在**（`/assets/` 前端产物、`/static/articleFile/` 用户上传都在出 mp4，模块也随镜像编入），前置只差一行 | **已打补丁（防御性，见下）** |
| CVE-2026-132779（`ssl_early_data` 过度 CPU，1.21.4–1.31.9） | `ssl_early_data on` | 否：0 处 | 不打 |

**CVE-2026-141138 为什么按防御性纳入**：它和其他“不可达就不打”的条目不一样——资源面已经真实存在
（`/assets/` 前端产物与 `/static/articleFile/` 用户上传都在出 mp4），模块已随镜像编入，前置条件只差一行 `mp4;`。
视频 location 的注释写着“特殊处理视频文件，支持流式传输”，将来为做伪流式（拖进度条）而加 `mp4;` 的可能性不低；
一旦加上，攻击者上传一个构造过的 mp4 就能触发堆溢出。补丁只改 `ngx_http_mp4_read_atom()` 一处
（读下一个 atom 头前先校验它是否落在父 atom 内），单文件、零 fuzz、模块当前根本不参与请求处理，
回归风险为零，所以按规矩 7 的“内存安全”口径纳入，而不是等它变成可达再补。

**非 CVE 但本项目可达的 HTTP/3 修复（本批次一并打上）**。我们开着 `listen 443 quic` + `http3 on`，
这四条都是客户端可触发或直接影响可用性的缺陷，属于"配置可达"口径：

| 上游 commit | 内容 | 为什么打 |
|---|---|---|
| fa2a49a47d3f | 零长度 CID 的客户端发 NEW_CONNECTION_ID 必须按 PROTOCOL_VIOLATION 拒绝（RFC 9000 19.15） | 客户端可发；与下一条同属零长度 CID 系列，一起打才不会留下半套状态 |
| ffb1810fd8ad | 零长度客户端 CID 应在所有 path 共用且永不 retire（问题出现在 1.25.0） | Chrome / OpenSSL / msquic 客户端在 NAT rebinding 或换端口后，所有包被丢（`no available client ids for new path`）直到 idle timeout，直接影响我们 HTTP/3 可用性 |
| c9486339df9d | 包处理期间被 retire 的 path 不得再使用 | NEW_CONNECTION_ID retire 掉当前 path 的 CID 后 `pkt->path` 指向 free list，同一数据报里后续 PATH_CHALLENGE 会在已释放 path 上应答 —— 内存安全，远程可触发 |
| 75f572494059 | transport parameter ID 被截断成 16 位 | 攻击者可用大 ID 的低 16 位冒充永久段（0x00–0x3f）已知 ID，让 nginx 误解参数 |

**未采纳的 1.31.10 / 1.31.11 改动**（记录原因，将来配置变化时重判）：

| 上游 commit | 内容 | 为什么不打 |
|---|---|---|
| 46ee78a0800a | HTTP/2 INITIAL_WINDOW_SIZE 超限应按连接错误（RFC 9113 6.9.2） | 仅协议一致性，无内存安全影响；且 1.29.2 该处结构已分叉（局部 `window_delta` 对上游的 `h2c->state.window_delta`），需手写错误码，违反规矩 3 |
| a364c8366b5b | send chain 回调校验缓冲区尺寸 | 防御性加固，需要过滤器产出畸形 buffer 才触发，当前无具体可达路径；体量 10KB、动 7 个文件 |
| 2c84628229bd / a12a232e6472 | `send_chain()` 无进展时不再重投事件（100% CPU 忙等） | 公告前置分别是 `ssl_early_data` 与后端 SSL 连接，我们都没有；补丁可零 fuzz 应用，需要兜底时可加 |
| 69b110d53ab9 / d59c45e95365 | 空 `root` 与未初始化路径字节 | 我们的 `root` 全是字面量，变量 alias 前缀非空，`$document_root` 未使用 |
| 5856b2b3b687 / cae53f32b0d6 / 2402d2f96d48 / 9788bab51f3b | resolver 名称长度限制与有符号溢出 | `resolver 127.0.0.11` 存在，但没有任何请求派生名字喂入（无变量主机 proxy_pass、无 upstream `resolve`、无 `ssl_ocsp`） |
| 6d81cb7c629b | QUIC 握手错误码被覆盖 | 只影响回给客户端的错误码，不影响安全 |
| e76b6746c92d | QUIC 备份 path 地址更新 | 问题出现在 1.31.0，1.29.2 不受影响 |
| 0e0c6edd9059 | `$ssl_curve` 在无会话时 `SSL_get_negotiated_group()` | 仅 OpenSSL < 3.5；镜像链 3.5.6 |
| dcc3bb25a44a | mail Auth-Wait 期间 `worker_shutdown_timeout` | 无 mail 块 |

补丁 ↔ 上游 commit ↔ 分叉评估（规矩 3 要求分叉文件单独评估）：

| 补丁文件 | 上游 commit | 1.29.2 分叉评估 |
|---|---|---|
| CVE-2026-141128-tls13-keepalive-handler.patch | 3a78ba90e976 | **分叉**：上游 12 个 hunk 有 4 个在 1.29.2 上 FAILED（`ngx_ssl_handle_recv` 的 WANT_READ 恢复点、`ngx_ssl_sendfile` 的 3 个）。1.29.2 的 12 个 saved handler 站点与上游一一对应，只是上下文不同，已按上游语义重生成精确 diff（12 hunk，零 fuzz）。落点核对：恢复点改为“仅当当前 handler 仍是 `ngx_ssl_write_handler` / `ngx_ssl_read_handler` 才恢复”，替换点改为“当前 handler 不是 `ngx_ssl_*_handler` 就替换”；与 nginx-1.31.11 源码的 12 处逐字一致 |
| CVE-2026-141138-mp4-truncated-atom.patch | 2ca0dc15151a | 上下文逐字节一致，零 fuzz、无行偏移。落点：`ngx_http_mp4_read_atom()` 在读 atom 头前校验剩余长度，moov 末尾残留 1–3 字节时不再把后续数据读进缓冲区覆盖已解析的 atom |
| QUIC-2026-1-reject-new-connection-id-zero-length.patch | fa2a49a47d3f | 上下文一致（行偏移 +1），零 fuzz |
| QUIC-2026-2-share-zero-length-cid-across-paths.patch | ffb1810fd8ad | 上下文一致（connid.c 行偏移 -13），零 fuzz |
| QUIC-2026-3-skip-retired-path-uaf.patch | c9486339df9d | 上下文一致（migration.c 行偏移 -1），零 fuzz；与 QUIC-2026-2 同改 `ngx_quic_free_path`，**必须在其后应用**，靠文件名序号保证 |
| QUIC-2026-4-transport-param-id-64bit.patch | 75f572494059 | 上下文逐字节一致，零 fuzz |

命名说明：这四条没有 CVE 编号，所以用 `QUIC-2026-<序号>-<slug>.patch`，序号即上游依赖序
（fa2a49a47d3f → ffb1810fd8ad → c9486339df9d 的 blob 链）。Dockerfile 的补丁循环是
`for p in /tmp/patches/*.patch` 的文件名序，**改名会改变应用顺序，删改文件名必须重新验证**。

验证（2026-12-29，本机 Windows，GNU patch 2.7.6）：

- 存量 7 条 + 新增 6 条按 Dockerfile 文件名序，在全新 `bundle/nginx-1.29.2` 副本上
  `patch -p1 -F0 --no-backup-if-mismatch` 全部 exit 0，**零 fuzz**（49975 与两条 QUIC 仅有行偏移，
  mp4 与 141128 零偏移）。
- 141128 重做版应用后与预期文件逐字节相同；最终树 12 处 handler 判定齐全，无 `.rej` / `.orig` 残留。
- mp4 补丁的针对性对照（最小配置 `location / { mp4; }` + 请求带 `?start=0`，打补丁镜像 vs 原版基础镜像）：
  构造 `ftyp + mdat + moov`（moov 数据区末尾留 2 字节残留）两种样本，打补丁版在读 atom 头之前就报
  `mp4 atom is truncated` 并返回 500；未打补丁版越过父 atom 继续读，直到文件尾才报 `mp4 file truncated`
  —— 正是上游描述的“把 moov 之后的数据读进缓冲区、覆盖已解析 atom”那条路径。两者 worker 都存活
  （最小样本里没有已解析 atom 可覆盖，所以没有复现崩溃，验证的是“越界读被拦住”而非完整 PoC）。
  另注：`ngx_http_mp4_read_moov_atom()` 在「moov 位于 mdat 之前且客户端请求整个文件」时会直接
  `NGX_DECLINED` 原样发文件，因此触发还要求 moov 在 mdat 之后（未做 faststart 的常见布局）或请求带
  `start` / `end` 范围；参数由攻击者自带，这不构成缓解。二进制层面也已确认：新镜像的 `sbin/nginx`
  含 `mp4 atom is truncated`，基础镜像不含。
- ABI：6 条新补丁都不新增结构体字段、不动 `ngx_http_request_t`（141128 只改函数体；QUIC 三条改
  `ngx_quic_path_t` 的 `cid` 语义与一个静态函数形参宽度；141138 只改 mp4 模块内部函数），
  brotli 阶段按 Dockerfile 既有逻辑应用同一份 `patches/*.patch`，布局一致。
- 容器编译与冒烟（2026-12-29，本机 Docker Desktop，完整构建 5m44s）：`nginx-patch` 阶段重编成功，
  brotli 两个 `.so` 时间戳为构建当日；`nginx -V` 与基础镜像逐项一致，仅缺 geoip / image_filter / xslt
  三个从未 `load_module` 的动态模块（文档既有例外）；`openresty -t` 对渲染后的 HTTP 与 HTTPS 两套模板
  均 `test is successful`（需 `--add-host poetize-java:127.0.0.1`，并把模板里的 `example.com` 占位符换掉——
  仓库原样模板会因 `valid_referers ... server_names ... example.com` 与同 server 的 `server_name example.com`
  撞车而报 `conflicting parameter "example.com"`，这是模板占位符问题，与补丁无关）；
  运行时冒烟：TLS 1.3 + keepalive 同连接复用两次请求均 200，POST 200KB body 后复用连接无卡死，
  `Accept-Encoding: br` 返回 `Content-Encoding: br`（证明 brotli 与新二进制 ABI 兼容），
  HTTP/2（curl 容器 `--http2`）返回 `ver=2` 200，QUIC/UDP 8443 监听正常、error.log 无 quic/Lua 报错、
  worker 全程存活。**HTTP/3 客户端冒烟未做**（本机 curl 不支持 `--http3`），QUIC 四条补丁只验证到
  编译、配置与监听层。

### 判定所依据的配置实测（三个配置文件合计）

此前将正则 map 记为 0 处不准确：`nginx.conf` 有访客 IP、日志筛选等正则 map，两套站点模板也有 `$label_id`、`$is_api_request` 等正则 map。CVE-2026-42533 的配置级规避在模板：article/sort 的 `$1`、`$2` 先单独 `set` 到普通变量，再与 map 输出变量组合；当前表达式没有先引用数字捕获、再触发 map 覆盖捕获的用法。后续修改这类表达式必须重新复核。

```
map 带正则 (~ 或 ~*)                  存在（相关数字捕获已用 set 保存）
ssi on                               0
slice 指令                            0
aio 指令                              0
grpc_pass                            0
proxy_protocol                       0
charset_map                          0
ssl_session_tickets off              1     ← 已关闭
ssl_session_tickets on               0
http3 on                             1     ← 仅 HTTPS 模板
listen ... quic                      1     ← 仅 HTTPS 模板
http2 on                             1     ← 仅 HTTPS 模板（default.https.conf:131）
alias location 总数                  16
其中同时含 rewrite                    0
其中同时含 try_files                  4     ← /admin、/assets/、/im/static/、/static（125283 前置）
alias + 正则捕获（$1/$2）             1     ← /static/articleFile/*（脚本捕获，已用 set 保存）
proxy_pass 主机含变量                 0     ← 变量仅在 URI（$indexnow_key）
upstream server resolve 参数         0
mirror / auth_request 指令           0
add_before_body / add_after_body     0
mail 块 / auth_http                  0
stream 块                            0     ← 123640 / 120967 的前置
ssl_protocols                        2     ← 两套模板均为 TLSv1.2 TLSv1.3（118899 前置）
resolver                             1     ← nginx.conf:88，Docker DNS，无请求派生名字喂入
ssl_early_data                       0     ← 132779 前置
underscores_in_headers               0     ← 141132 前置（默认 off）
fastcgi_pass / scgi_pass / uwsgi_pass 0    ← 141132 前置
$document_root                       0     ← 141133 的泄露通道
ssl_stapling on                      0     ← 两处显式 off（default.https.conf:25/549），141135 前置
ssl_ocsp / ssl_verify_client         0     ← 141135 前置
mp4 指令                             0     ← 只有 add_header Content-Type video/mp4；mp4 资源真实存在（/assets/、/static/articleFile/ 用户上传），141138 按防御性打
子请求来源（ssi / addition / auth_request / mirror / ngx.location.capture）  0  ← 137663 前置
keepalive_timeout（客户端）           2     ← nginx.conf:193 与模板:42，141128 前置
```

## 结论一句话

命中面原有两条：**CVE-2026-95101**（仅自建 HTTPS + HTTP/3 时可达）与 **CVE-2026-49975**
（只要 HTTPS 模板的 `http2 on` 生效就可达，即所有真实域名部署，影响面比 95101 大得多）。
均已打补丁，其余 9 条全部不可达，另 13 条由 OpenResty 上游回补。
2026-11-18 批次（官方 10 条）命中五条，均已打补丁：**123007 / 123633 / 121810**（RCE 链）、
**118899**（TLS 1.3 请求体死循环，major，v5.2.22 补）、**125283**（alias + try_files 越界，v5.2.22 补）；
123634 / 113425 / 123640 / 120967 在当前配置不可达，120993 不影响 1.29.2，判定与分叉评估见第四节。

2026-12-09 批次（1.31.10 一条 + 1.31.11 六条）命中一条：**CVE-2026-141128**（TLS 1.3 keepalive 段错误），
另加四条无 CVE 编号但配置可达的 HTTP/3 修复（零长度 CID 两条、retire path 的内存安全一条、
transport parameter ID 截断一条），以及一条防御性补丁 **CVE-2026-141138**（mp4，当前无 `mp4;` 指令不可达，
但 mp4 资源与用户上传面真实存在、前置只差一行），均已打补丁；137663 / 141132 / 141133 / 141135 / 132779
在当前配置不可达，未采纳的 1.31.11 Bugfix 清单与原因见第五节。

**“等价 1.31.11” 的口径**：指“配置可达的 CVE + 可达的内存安全/可用性缺陷”全部回补，不等于逐字节等价。
1.31.9 起还有两条 `Change:` 加固（拒绝没有冒号的头行、拒绝 chunked 请求体框架开销过大）和一批
Bugfix 未纳入本目录；它们不是 CVE，也未在当前配置下判定为可达，需要时按第五节的未采纳表单独评估。

**注意**：本文件第一版把 2026-11-18 批次记成 5 条，只审了 RCE 链、漏了 118899 与 125283，
v5.2.21 因此少打两个补丁，v5.2.22 修正。漏洞清单以 nginx.org 公告页为准，第三方文章只作线索。

**注意**：这个结论绑定当前配置。若将来去掉 map 相关数字捕获的 `set` 隔离、开启 `ssi` / `slice` / `aio`、
改用 gRPC 上游，或把 `ssl_session_tickets` 打开，对应的 CVE 前置条件可能成立，必须重新评估。
第五节新增的触发条件同理：开启 `ssl_early_data` 或 `underscores_in_headers`、引入 fastcgi / scgi / uwsgi 后端、
在 `root` / `alias` 里用变量并把 `$document_root` 输出给客户端、打开 `ssl_stapling` 或 `ssl_ocsp`、
启用 `mp4` 指令、引入会创建子请求的模块（ssi / addition / auth_request / mirror / `ngx.location.capture`），
分别要重判 132779 / 141132 / 141133 / 141135 / 141138 / 137663；`resolver` 一旦有请求派生名字喂入
（变量主机 proxy_pass、upstream `resolve`、`ssl_ocsp`），还要重判那四条 resolver 修复。

## 为什么 CVE-2026-49975 会被审计漏掉

nginx 官方**没有把它当 CVE 处理**：

1. advisories 页面至今没有这个条目；
2. nginx 1.29.8（2026-04-07）的 changelog 把 `max_headers` 记为 `Feature:`，不是 `Security:`；
3. CVE-2026-49975 这个编号由 CNA 分配给了 Apache httpd 变体，nginx 只是社区用它统一指称。

攻击本体（HTTP/2 Bomb，oss-security 2026-06-03 披露）：滥用 HPACK 动态表索引，
一个请求携带数千个指向同一头部的单字节索引，每个索引在服务端产生约 70 字节的元数据分配
（放大比约 5700:1），再借流控停滞（零窗口 + 周期性 WINDOW_UPDATE）把已分配的内存锁死不释放。
单连接、小 VPS 上几十秒可耗尽数十 GB，worker 直接 OOM，且不需要认证。

我们的修复：把 1.29.8 引入的 `max_headers` 指令（默认 1000 个请求头）回补到 1.29.2。
官方 commit `365694160a85229a7cb006738de9260d49ff5fa2` 在 OpenResty bundle 的 1.29.2 源码上
全部 hunk 干净应用（OpenResty 只改过同文件的 `no_error_pages` 相关段，不与补丁 hunk 重叠）。

**教训：审计的输入不能只有 advisories 页面。** nginx 把协议滥用类防御记为 Feature 时，
advisories 不会出现条目，按页面清单对账就会结构性漏掉。审计输入改为：
advisories 全量 + CHANGES 全量（Security 与 Feature 都要过）+ HTTP/2 生态披露（oss-security）。

### 补丁行为实测（真实容器 + 真实 HTTP/2 连接）

两个容器：打补丁的完整镜像 vs `openresty/openresty:1.29.2.5-alpine` 原版（无补丁），
同一份最小配置（`listen 443 ssl` + `http2 on` + 自签证书），同一 h2 客户端脚本
（真实 ALPN 协商 + 真实 HEADERS 帧，非 curl 模拟）：

| 请求形态 | 无补丁原版 | 打补丁版 |
|---|---|---|
| 1 个头（正常请求） | 200 | **200**（功能无回归） |
| 100 个头 | 200 | 200 |
| 1100 个头 | **200（放行）** | **400（拒绝）** |
| 5000 个 4KB Cookie 索引（炸弹形态） | 连接终止 | 连接终止 |
| 8000 个同上 | 连接终止 | 连接终止 |

关键差异在第 3 行：1100 头落在旧版 `large_client_header_buffers`（默认 4×8k ≈ 32KB）
之下、新 1000 头上限之上——这正是 HTTP/2 Bomb 的攻击窗口：每个头在服务端解码都要分配
约 70 字节元数据，攻击者保持连接数在"能过缓冲区限制"的区间内反复打，配合流控停滞锁内存。
补丁把硬上限压到 1000，服务端在解码计数处提前拒绝，单请求元数据分配被限死在约 70KB 内。

注意本测试是 max_headers 行为验证 + 双版本对照，不是完整 Bomb PoC 复现
（完整攻击还需要 WINDOW_UPDATE 流控停滞与多连接并发，属于攻击复现范畴）；
防线存在性与生效点已由 1100 头的对照差异证明。

## 为什么 CVE-2026-90439 不适用

1.30.4 → 1.30.5 针对它的修复落在 `src/event/quic/ngx_event_quic_openssl_compat.c`，
该文件仅在 OpenSSL < 3.5（`NGX_QUIC_OPENSSL_COMPAT`）时参与编译。基础镜像链接的是
OpenSSL 3.5.6，走原生 QUIC API，**受影响的代码根本不在二进制里**。

复核办法（在补丁构建阶段执行）：

```bash
grep -c NGX_QUIC_OPENSSL_COMPAT objs/Makefile   # 期望 0
```

## 构建阶段怎么用这些补丁

`Dockerfile` 的 `nginx-patch` 阶段：

1. 下载官方源码包 `openresty-1.29.2.5.tar.gz`（含 `bundle/nginx-1.29.2` 与全部 18 个 add-module）
2. 在 `bundle/nginx-1.29.2` 内依次 `patch -p1` 应用本目录的 `*.patch`
3. 用与基础镜像 `openresty -V` **逐项一致**的 configure 参数重编 nginx（`--with-compat` 保证
   与镜像内已有动态模块签名兼容）
4. 只把 `objs/nginx` 覆盖进最终镜像的 `/usr/local/openresty/nginx/sbin/nginx`

## 目录里除了补丁还有什么

`lua-default-path.snippet` —— 不是 CVE 补丁，是编译期必需的一段拼接：OpenResty 官方
`./configure` 会往 `ngx_lua/config` 末尾追加一段脚本，生成 `LUA_DEFAULT_PATH` /
`LUA_DEFAULT_CPATH`，也就是 `nginx.conf` 里 `lua_package_path "...;;"` 中 `;;` 展开的内容。
我们直接调 nginx 的 configure（而非 openresty 的），少了它会导致
`require "resty.redis"` / `require "cjson"` 全部找不到——站点看似正常，但封禁、真实 IP
解析这些 Lua 链路会成片失效。构建阶段会把它 `cat` 到 `ngx_lua/config` 末尾。

## 新增补丁的规矩

1. 先在 nginx 官方 advisories 确认 1.29.2 落在 Vulnerable 区间内；
2. 在本项目配置里找出真实前置条件，找不到就不打；
3. 补丁**从上游源码 diff 原样生成，不要手写**——优先挑 1.29.2 与修复版本之间该文件逐字节相同的，
   这样应用零风险；文件已分叉的需要单独评估并写进本文件；
4. 提交前先 `patch -p1 --dry-run` 验证；
5. 构建后必须核对三件事：`nginx -V` 与基础镜像一致（**例外**：geoip/image_filter/xslt
   三个从未 load_module 的动态模块已从自编译参数中移除，核对时排除这三项，动态模块加载兼容由
   `--with-compat` 保证，brotli 已实测）、`nginx -t` 通过、Lua 与动态模块可正常加载；
   注意 `--with-http_v3_module` 不在移除之列：default.https.conf 的 `listen 443 quic`
   依赖它，2026-11-13 曾被当成未使用配置误删，导致 CI 的 nginx -t 报
   `the "quic" parameter requires ngx_http_v3_module`；判断"未使用"必须以全部
   conf/template 的实际指令为准，不能只看 load_module；
6. 审计输入是三份材料合起来：advisories 全量、CHANGES 全量（Security 与 Feature 都要过，
   CVE-2026-49975 就是只看 advisories 漏掉的）、HTTP/2 生态的跨软件披露（oss-security）。
7. 没有 CVE 编号的修复，只有在“当前配置可达，且属于内存安全或直接可用性”时才纳入，
   并在判定表里与 CVE 分开标注口径（第五节的四条 QUIC 修复即此例）。有 CVE 编号但当前不可达、
   而**资源面已存在且前置只差一行指令**的内存安全漏洞同样纳入，标注为“当前不可达 + 防御性”
   （CVE-2026-141138 即此例：mp4 资源与上传面都在，缺的是 `mp4;`）。
8. **补丁文件名就是应用顺序**（Dockerfile 是 `for p in /tmp/patches/*.patch`）。多条补丁改同一个函数时，
   必须把依赖序固化进文件名（`QUIC-2026-1/2/3` 即上游 blob 链顺序），改名或删文件后要重新做全量 `-F0` 验证。

## OpenResty 自带模块审计（2026-12-29）

本节回答“OpenResty 本身有没有需要打补丁的 bug”。结论：**没有必须打的**，但有两条值得知道的可达项。

基线与最新对照：

| 组件 | 我们的 1.29.2.5 bundle | OpenResty 1.31.9.1（2026-11-23） | 上游最新 |
|---|---|---|---|
| nginx | 1.29.2（backport 到 1.31.1） | 1.31.9 | 1.31.11 |
| lua-nginx-module | 0.10.31rc2 | 0.10.32rc8 | v0.10.32rc9 |
| lua-resty-core | 0.1.34rc2 | 0.1.35rc3 | — |
| lua-resty-lock | 0.09 | 0.10 | — |
| LuaJIT | 2.1-20260415 | 2.1-20261117 | — |
| lua-resty-openssl | 1.7.1 | 1.10.0 | — |
| encrypted-session | 0.09 | 0.11 | — |

**截至 2026-12-29，OpenResty 还没有发布包含 nginx 1.31.10 / 1.31.11 修复的版本**（最新 1.31.9.1 = nginx 1.31.9），
所以“升级 OpenResty”这条路拿不到本批 CVE，仍然只能自行回补。

判定依据（我们 Lua 的真实用法）：`rewrite_by_lua_file` ×5、`access_by_lua_file` ×2、
`init_worker_by_lua_block`、`log_by_lua_block`；resty.redis（cosocket + `set_keepalive` 连接池）、cjson.safe、bit、
ngx.errlog、ngx.shared（只用 add / get / set）、`ngx.timer.every`（仅 init_worker）、`ngx.re`（2 处）、
`ngx.header.content_type`、`ngx.exit` / `ngx.redirect`。**没有用到**：ngx.ctx、ngx.thread、coroutine、
`ngx.location.capture`、receiveuntil、shdict 的 push / pop / llen / ttl、sslhandshake、ngx.pipe、setoption、
set_serialized_session、balancer_by_lua、ssl_*_by_lua、lua_ssl_key_log、`ngx.req.read_body`。

lua-nginx-module 0.10.31rc2 → v0.10.32rc9 共 106 个提交，其中与崩溃 / 安全相关且需要判定的：

| 上游 commit | 内容 | 本项目可达性 | 处理 |
|---|---|---|---|
| a7733460bc | 构建默认 `host:port` 池 key 时消耗了持有 host 字符串的栈引用，LuaJIT GC 可能在 connect 期间释放该串（ASan UAF） | **是**：`red:connect(host, port)` 走默认池；我们的 bundle 确认是旧写法（`ngx_http_lua_socket_tcp.c:1137-1141`） | 4 行，可评估回补（见下） |
| e19743f3e5 | 请求体被拒或经输出过滤器终结时，error_page 内部 / 命名 location 重定向会清掉 `r->ctx`，旧上下文上挂起的 cosocket / light thread / timer 可能对 NULL 或新 ctx 恢复 → worker 崩溃、响应体损坏、“http request count is zero” | **触发面存在**：我们有 `error_page 404 = @handle_404`、`error_page 403 = @handle_403` 等命名 location，rewrite / access 阶段有 Redis cosocket | 不建议回补：18 个文件 / 84KB，跨 106 个提交 |
| db3283df0c / 9661d95b5c | 同一周期释放多个池槽位时排队连接不会全部恢复（突发下排队超时而槽位空闲）；排队连接的槽位归属 | **是**：三个 Lua 都用 `set_keepalive` 连接池 | 可用性问题；前者 5KB，后者 110KB |
| c686ddb6f2 | exdata2 的 coctx 可能是请求池分配的陈旧值，timer 保留的协程会解引用已销毁请求的上下文 | 大概率否：timer 只在 init_worker 创建，不持请求 ctx | 不打 |
| 5079ce71b1 | shdict push / pop / llen 在解锁后读 `sd->value_len`（竞态） | 否：只用 add / get / set | 不打 |
| 85db24ed9e | shdict FFI store / incr 的键 > 65535 字节被静默截断，随后按截断长度定位 value | 否：键是 IP / 事件名 | 不打 |
| 9745bf7e0e | `shdict:ttl()` 在过期瞬间返回 0 / not found | 否：不调 ttl() | 不打 |
| 673c8dda1a | PCRE（非 PCRE2）编译路径在 `pcre_fullinfo()` 失败后仍返回 NGX_OK | 否：镜像链 pcre2，PCRE1 分支不参与编译 | 不打 |
| 48d5628442 / 20acb75174 / 63ee6e1eb0 | receiveuntil 相关 SIGSEGV / UAF / keepalive 恢复 | 否：不用 receiveuntil | 不打 |
| 7222e1a112 | 请求 socket 取消后恢复客户端中断监控（87KB） | 否：不用 `ngx.req.socket` | 不打 |
| fc90cf4e0a | `ssl_client_hello_by_lua` / `ssl_certificate_by_lua` 下 QUIC 连接可能被 drain 释放 | 否：不用这些阶段 | 不打 |
| 9c61e3da00 | 伪造 OCSP 响应可绕过签名者校验 | 否：无 OCSP | 不打 |
| 56edb20fb6 / 4e2fa11318 | verify_client 出错时客户端 CA 名单 double-free / `ssl.set_serialized_session` 栈溢出 | 否 | 不打 |
| 57cfdc3546 / 43c620962d | 子进程继承无关请求的管道 fd / TLS key-log 文件权限 | 否：不用 ngx.pipe、lua_ssl_key_log | 不打 |
| f4183362ba | ssl_*_by_lua 系列加固 | 否 | 不打 |
| 09b8fe9280 / 583f0f4454 | Lua 子请求相关 | 否：不建子请求 | 不打 |
| 74645841ce / 4070709747 / 84cc201565 | ngx.ctx 泄漏 / 过滤器截断 Lua ctx / `ngx.flush` 缓冲回收 | 否：不用 ngx.ctx 与过滤器阶段 | 不打 |
| c299fcf48a / 7d189b3948 / ef9ac4dfab / 62d9257fba / 52e974282e | balancer_by_lua 系列 | 否 | 不打 |
| 6f90f226d6 | 覆盖从上游复制的响应头失败 | 大概率否：我们只对自身 403 设 Content-Type | 不打 |
| LuaJIT 20260415 → 20261117 | FFI 数组初始化边界、位运算转换错误、64 位指针符号扩展、JIT 转换与存储代码生成 | 理论适用（我们用 `bit`、跑 JIT），但定点回补需要重编 LuaJIT | 不打 |

回补可行性（若要打 a7733460bc）：`nginx-patch` 阶段的 configure 带 `--add-module=../ngx_lua-0.10.31rc2`，
所以模块源码可以打补丁；但现有循环是 `cd bundle/nginx-1.29.2` 后 `patch -p1`，**GNU patch 拒绝带 `..` 的路径**
（实测报 `can't find file to patch`），因此模块补丁需要单独一个循环（`patch -p1 -d ..`，cwd 回到 `bundle/`）或独立子目录。
brotli 阶段不需要模块补丁，但它的循环会遍历同一目录，改动要一并回归。

两条可选路径（需要决策，未擅自实施）：

1. 只回补 a7733460bc（4 行 UAF）。风险最低，覆盖面也最小。
2. 把 ngx_lua + lua-resty-core 一起升到 0.10.32rc8 / 0.1.35rc3。等同于动基线，需要完整回归，
   而且仍然拿不到 nginx 1.31.11 的 CVE 修复；`encrypted-session` v0.11 还会让旧 session token 全部失效
   （新 token 用新随机 IV + HMAC-SHA256），升级前必须公告。

## 动态模块必须用 OpenResty 源码编译

这一节记录一个曾经导致全站不可访问、排查了一整天的构建缺陷。

**结论：任何第三方 nginx 动态模块，都必须用 OpenResty 源码包里的 `bundle/nginx-<ver>` 编译，不能用 nginx.org 的官方源码；并且主程序应用了哪些补丁，模块编译源码就必须应用同一份补丁。**

后半句是 v5.2.14 的事故根因：`CVE-2026-49975` 在 `ngx_http_headers_in_t` 中间插入 `count` 字段，导致其后所有成员偏移 `+8`。主程序打了补丁、brotli 没打，模块仍按旧偏移读取 `headers_out.content_type`，表现为「配置全对、模块已加载、`nginx -t` 通过，但完全不压缩」。这比段错误更难发现，因为它不产生任何报错。

brotli 只是第一个踩到的，不是它特殊：它恰好访问了被移动的位域字段。换成别的模块，只要访问结构体尾部，一样会中招。

OpenResty 对 nginx 打了补丁，1.31 这一代的补丁改变了 `ngx_http_request_t` 的尾部布局。
`--with-compat` 只放宽模块签名校验，**不解决结构体 ABI 差异**，所以模块能正常加载、
平时也看不出异常，直到访问到被移动的位域字段。

### 症状

`sendfile on` + `brotli on`，任何带 `Accept-Encoding: br` 的静态文件请求都返回空响应，
`error.log` 里是 `worker process exited on signal 11`。直连源站且不带 br 时完全正常，
所以只看功能测试很容易漏掉。

### 先后顺序（错了会白查很久）

brotli 的 body filter 拿到 `in_file` 的 buf、`pos` 为 NULL，而 `ngx_buf_size()` 对
非内存 buf 走 `file_last - file_pos` 分支，返回非零长度，绕过 `input_size == 0` 的检查，
NULL 直接进了 libbrotlienc 内部的 memcpy。

`in_file` 的 buf 之所以没被读进内存，是因为 copy filter 的 `ctx->need_in_memory` 为 0。
而它本该由 brotli header filter 设置的 `main_filter_need_in_memory` 来决定——这个位域
写错了位置，运行时永远读到 0。

### 实测对照（同一份 ngx_brotli 源码，只换编译用的 nginx 源码）

| OpenResty | 编译用源码 | `sendfile on` + 带 br 压测 |
|---|---|---|
| 1.29.2.5 | nginx.org 1.29.2 | 正常（生产长期运行） |
| 1.29.2.5 | bundle 1.29.2 | 正常 |
| 1.31.8.1 | nginx.org 1.31.8 | 6 次请求全部 signal 11 |
| 1.31.8.1 | bundle 1.31.8 | 100 次请求全部 200，零崩溃，`Content-Encoding: br` |

反汇编可见两个版本模块写入的位域偏移不同，1.29 上与运行时读的位置一致，1.31 上不一致。
1.29 那一代 OpenResty 的补丁没有移动这段布局，所以一直没暴露——不是设计正确，是恰好对齐。

哪些模块容易中招，取决于它访问结构体的哪一部分：

| 模块访问的字段 | 风险 | 例子 |
|---|---|---|
| 结构体前部的指针（`headers_out`、`connection`、`pool`） | 低 | echo、headers-more |
| 变量表、请求参数（`variables`、`args`） | 低 | set-misc、redis2 |
| 结构体尾部的位域（`main_filter_need_in_memory`、各类 flag） | **高** | brotli |

OpenResty 的补丁改动集中在结构体后半部分，所以只有访问尾部位域的模块才会踩到。
不崩不代表没问题：偏移错了但恰好读到 0 且该字段不影响逻辑时，就是长期的静默错误。

### 验证时容易漏的一步

本地复现必须显式写 `sendfile on`。nginx 默认是 `off`，此时 copy filter 会把文件 buf
强制读进内存，`pos` 不为 NULL，怎么压都不崩——这正是这个问题被误判成"只在生产出现"
的原因。

### 现状

Dockerfile 已改为从 `openresty.org` 下载源码包、在 `bundle/nginx-<ver>` 里编译模块；
下载失败或补丁应用失败时直接失败，不退回 nginx.org 源码，也不降级为主程序未打补丁的旧二进制。
模块编译前会先应用 `patches/*.patch` 的全部补丁，与最终 nginx 二进制保持同一份源码布局。
修复后 1.31.8.1 也可用，是否升级另议。

## 通用攻击事件：采集边界与实现

本框架按行为分类，不按 CVE 编号添加计数器。复用现有 Redis 与 `poetize:security:blacklist:<IP>`，由 `ban_check.lua` 的 access 检查拒绝后续正常请求。Java 的 `/admin/security/blockIp` 受站长鉴权保护，没有专供 nginx 调用的内部封禁入口；因此采用 Lua 直接写临时封禁，既有管理员/更长封禁通过 `SET NX EX` 保留。

| 层次 | 已有能力 | 本次补充 |
|---|---|---|
| Java 请求防护 | 恶意路径、路径遍历、URI 路径内 SQL/XSS 特征、缺参探测，共用 1 小时累计 3 次后封禁 24 小时 | 不重复统计后端响应 |
| 身份与频率 | 搜索引擎伪装验证、脚本/未验证蜘蛛高 301 守卫、接口 `@RateLimit` 限流 | 复用 never-ban 与最终黑名单键，接口限流本身不升级黑名单 |
| nginx 解析/协议 | max_headers 与 HTTP/3 补丁拒绝非法流量 | E1/E4/E5 计数；E2/E3 仅观测；E6 可选启用；E7 计 deny 规则命中 |

设计：每 worker 用 1MiB 原生错误 ring 与 1024 项有界队列；`log_by_lua` 最多消费 128 条日志，按消息开头白名单及 connection/status 关联，热路径不扫描 URI/UA，也不做网络 IO。0.1 秒 timer 每批最多刷 128 个事件，Redis 以自己的 `TIME` 为跨实例时钟；单次 EVAL 完成时间戳 `LPUSH`、`LTRIM`、从尾部剔除窗口外条目、阈值判定和封禁。每个 IP/事件列表最多 threshold+1 项，入队/出队摊销 O(1)；配置阈值上限 4096，单次清理最坏 O(threshold)。正常请求新增工作固定有界，正常负载不产生任何 Redis EVAL（实测 0 次）；Redis 故障丢弃积压、退避 5 秒并放行。`NGINX_ATTACK_ENABLED=false` 时 `collection_enabled()` 直接短路，不再注册 timer、不进 log 阶段函数。

### 本地性能对照（同镜像三模式微基准）

对照方式：同一补丁镜像、2 worker/128MiB、保留真实 IP 解析 + Redis 黑名单 + xdb 路径，TLS HTTP/1.1 keepalive 1KiB 静态响应，16/64 并发各 5 次随机顺序 8 秒采样（30 样本、230911 请求零错误）。三模式：原版（无 hook/error 级日志）、总开关关闭、默认开启。这是本地微基准，不代表线上容量，也不覆盖 HTTP/2。

修复前（框架首次压测）发现两个回归并已修复：

1. **`error_log` 提到 info 后正常请求日志放大**：每个请求约 277 字节额外日志。根因是 `ban_check.lua` 的 vectorIndex 加载日志用 info 级——而这暴露了一个更早的缺陷：`access_by_lua_file` 每次请求重新执行整个文件块，文件顶层 `local v4_vindex` 等变量随请求重建，注释里宣称的"worker 级缓存"从未生效，等于**每个请求重载一次 512KiB vectorIndex**（原版 error 级日志只是把这个成本藏住了）。
2. **总开关关闭不等于回到原版**：hook/ring/共享字典/log 函数调用仍保留。

修复后状态：

- `ban_check.lua` 的 xdb 状态移入 `package.loaded["poetize.ban_check.xdb"]`，真正实现 worker 级缓存；实测集成日志中三个容器合计仅 4 条加载日志（每 worker 首载 1 条），修复前为每请求 1 条。这也顺带消除了每请求 512KiB 的重复分配。
- vectorIndex 加载日志降为 notice（只在真正加载/重载时出现）；`error_log` 保持 info——E1 的原生拒绝（`client sent too many header lines`）是 info 级，降回 error 会漏采 E1。info 级下正常流量的残余日志只有 keepalive 断开一条（约每连接 1 条，1000 个新连接实测 361KB）。
- `NGINX_ATTACK_ENABLED=false` 时 log 阶段与 init_worker 均被 `collection_enabled()` 短路，新增成本只剩配置声明。

修复前的中位数对照（供参考）：16 并发吞吐与原版持平（差异在噪声内）、CPU +4.9%；64 并发吞吐 −3.5%、CPU +9.4%、P95 92.71ms 对 91.96ms。修复后的复测数字见 `temp/nginx-events-perf/results.json`（修复前基线存档 `results-prefix.json`），判定以复测为准。

| 事件 | 已验证原生特征/状态 | 默认开关、阈值与动作 |
|---|---|---|
| E1 | `client sent too many header lines`，400 且 `$http2=h2`；不把所有 h2 400 当头超限 | 开；60 秒内第 11 次封 600 秒 |
| E2 | 本地 QUIC 数据报真实产生 `quic too short dcid in initial` | 开；仅日志观测，阈值 20 预留、不参与封禁 |
| E3 | 大 HTTP/2 头真实产生 `client sent too large header ... while processing HTTP/2 connection`，GOAWAY=11 | 开；仅日志观测，阈值 20 预留、不参与封禁 |
| E4 | `client sent invalid ...` 加 400；本地非法头名触发 | 开；60 秒内第 21 次封 600 秒 |
| E5 | `client sent too long URI`、`client sent too long header line`；414 或对外 400，内部 494 不直接出现在 access 状态 | 开；60 秒内第 11 次封 600 秒；身份不可得时仅观测 |
| E6 | 无 upstream 的本地 400/404/405，且未归入其他解析事件 | 关；启用后 60 秒内第 121 次封 600 秒 |
| E7 | deny location 内 `set $attack_probe 'E7'` 显式标记，出口 403/444；不靠状态码推断 | 开；独立窗口 3600 秒内第 3 次封 86400 秒 |

正常 1/100 头请求均为 200；默认容忍偶发畸形/超限，但共享公网出口仍可能聚合错误，需按运维日志调阈值。E6 易被过期资源触发且与已有后端防护重叠，默认关闭；SPA 改写为 200 的未知路径不可见。

E7 补齐"就地拒绝但不计数"的缺口：安全防护规则原本直接 `return 403/444`，请求既不进 upstream 也不落在 E6 的状态集合里，扫描器换路径即可持续访问。改为在每条 deny location 内打标后，命中经同一套滑动窗口与 `COUNT_AND_BAN` 累计。窗口/时长为按事件覆盖（`ev.window or window`、`ev.ban or ban_ttl`），E1~E6 仍用共享的 60/600。口径对齐 Java `SecurityFilter` 的 `ATTACK_THRESHOLD=3` / `IP_ATTACK_EXPIRE_TIME=3600` / `IP_BLACKLIST_EXPIRE_TIME=86400`，封禁写同一个 `poetize:security:blacklist:<ip>`；Java 侧 `setIfLonger` 只延长、Lua 侧 `SET NX` 不覆盖，双方都不会缩短管理员的长封/永久封禁。空 UA、视频防盗链、`ban_check.lua` 的 403 与 `/internal/monitor/` 健康端点不打标，只拒不计数。标记变量必须在每个能产出 403/444 的 server 块用 `set $attack_probe ''` 声明，且 log 阶段只在 403/444 时读取——否则未初始化变量 WARN 会挤占 1MiB 原生错误 ring，削弱 E1/E4/E5 归因。

归因安全边界：早期 400/414 可能在 rewrite 与身份头读取前结束，不能只读 `$real_client_ip` 的 remote 回退。采集器复用 `core.resolve` 重算并回写统一变量；代理模式缺身份头时仅记 `identity_unavailable`，不能封 CDN 对端。只有显式 `REAL_IP_HEADER=off` 的纯直连模式允许按 remote 计数。E2/E3 的原生日志只有连接对端，即使能够稳定触发也不具备可靠访客身份，因此始终仅观测。前置代理必须覆盖身份头并限制源站回源入口；本框架沿用现有信任链，不为客户端自报头增加新的可信保证。

兼容边界：Lua 与 Java 的 never-ban 均排除非公网、自身 IP/CIDR、可信 IP/CIDR。直接写黑名单的原因必须用 `cjson.encode(reason)` 保存为 JSON String；裸串会使 Java `RedisUtil.get()` 反序列化失败并删键。多实例必须连同一 Redis 数据库，共享 `poetize_runtime` 卷仅共享自身地址探测结果。

生产模板真实流量验收顺带暴露并修复了三处存量缺陷（改动前即存在，与 E7 无关，但会削弱计数可靠性或使豁免失效）：其一，`server_name _` 的 default_server 不执行 `real_ip_resolve.lua`，而 http 级 `map $real_client_ip_resolved $real_client_ip` 与 `log_format` 仍会读该变量，Host 不匹配的请求每次都在 log 阶段产生 `using uninitialized "real_client_ip_resolved"` WARN，按 IP 直连扫描会持续挤占原生错误 ring；现与 `$attack_probe` 一样在这些 server 块显式 `set` 为空。其二，`ban_check.lua` 在 access 阶段读 `$real_client_ip` 会触发上述正则 map，覆盖正则 location 的 `$1`；附件强制下载 location 的 `alias .../$1` 因此退化成 `articleFile` 目录，存在的 `.php/.py/.js/.sh` 附件被 301 到加斜杠的 URL 而下载不到，现改用 `set $article_file_path $1` 隔离（与 `/article/`、`/sort/` 预渲染 location 既有做法一致）。其三，IndexNow 验证 location 的 `proxy_pass http://poetize-java/$1.txt` 同因被覆盖成 `/.txt`，而 `IndexNowController` 对空 key 直接 404，故 keyLocation 回调经此 location 拿不到 key；现改用 `set $indexnow_key $1`。注意口径：IndexNow 提交是同步接受（200/202，202 即"key 校验待定"），Bing 后台 Submitted Urls 只记录提交、不记录所有权校验结果，站点也仍会被普通抓取索引，因此"后台有提交记录、文章有索引"不能反推 key 文件可达；判定要看生产 Java 日志有无 `IndexNow key 验证文件请求命中`，或直接请求 `https://域名/<bing_api_key>.txt` 是否 200。覆盖窗口自 2026-07-12 `ban_check.lua` 在 access 阶段读 `$real_client_ip` 起（此前无 access 阶段 Lua，捕获不被覆盖）；正则 map 本身更早即存在，10-15 只是换了 map 的源变量。后两处说明：正则 location 的捕获组若在 access 阶段之后才消费（`alias`/`proxy_pass`），必须先用 `set` 落到普通变量；`rewrite ... $1 break` 在 rewrite 阶段即时消费，不受影响。

不新增以下专用埋点：CVE-2026-42055（grpc/proxy_protocol）、56434（ssi）、60005（slice）、15176（alias+rewrite）、97205（aio）、48142（charset_map）在当前配置无对应入口；42533 按上述捕获隔离规避，不能再以正则 map 为 0 判定；90439 受影响代码不在二进制内；97629 的 session tickets 已关闭；1642 是 nginx 到上游方向的问题，不能靠客户端攻击事件归因覆盖。已有二进制与补丁保持不变。

复现入口为 `scripts/test_nginx_attack_events.py`（本机 Docker、Python h2，`NGINX_EVENTS_TEST_IMAGE` 可指定现有补丁镜像）与 `scripts/test_nginx_ip_guard.lua`（LuaJIT）。集成入口先渲染生产 HTTP/HTTPS 模板跑 `nginx -t`，再用整份 HTTP 模板起真实 nginx 与上游桩跑明文流量：同一访客换三条不同 deny 规则的路径必须累计封禁且此后首页/文章页均 403，18 条合法出口（SPA、SEO/RSS、后台、geojson、附件别名、ACME）零 403/444 零计数，脚本附件真正带 `Content-Disposition` 下载，IndexNow 回源路径不被覆盖，健康端点与空 UA/Host 不匹配的拒绝只拒不计数，error_log 无未初始化变量 WARN；随后是最小配置下的真实 ALPN h2、E1/E4/E5/E6、E7 打标与未打标 403/444 区分、E2/E3 观测、跨实例阈值/拒绝、never-ban、TTL、开关和 Redis 故障。结果 JSON 与原始容器日志留在忽略的 `temp/nginx-events-test/`。模板校验只替换测试证书与必要的 referer 渲染，不把最小测试配置当作生产模板校验。部署者开关、日志与精确解封命令见 `docs/排障指南.md` 第 6 节。
