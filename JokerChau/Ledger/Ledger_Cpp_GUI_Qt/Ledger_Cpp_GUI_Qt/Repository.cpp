#include "Repository.h"

#include <QDebug>
#include <QSqlError>
#include <QSqlQuery>
#include <QStringList>
#include <QVariant>
#include <QJsonArray>
#include <QJsonDocument>

namespace {
constexpr auto kCreateTableSqlResource = ":/MainWindow/createTable.sql";
constexpr auto kInsertRecordResource = ":/MainWindow/insertRecord.sql";
constexpr auto kInsertItemResource = ":/MainWindow/insertItem.sql";
}

Repository::Repository() {
    // 在控制台加载已有的数据库驱动
    qDebug() << QSqlDatabase::drivers();
    // 如果所用SQLite驱动不存在则在控制台警告驱动不存在，以便于后续排查问题
    if (!QSqlDatabase::isDriverAvailable("QSQLITE")) {
        qWarning() << "QSQLITE driver is not available";
        return;
    }

    // 添加一个名为databaseName内容的数据库，并设置其路径为databasePath
    QSqlDatabase db = QSqlDatabase::addDatabase("QSQLITE", databaseName);
    db.setDatabaseName(databasePath);
    // 打开失败则在控制台警告
    if (!db.open()) {
        qWarning() << "open failed:" << db.lastError().text();
        return;
    }

    // 确保数据库中的表都存在
    const Error err = ensureAllTableExist(db);
    if (err != Error::NoError) {
        // 将错误码转换成int类型输出
        qWarning() << "ensure tables failed, error code:" << static_cast<int>(err);
    }
}

Repository::Error Repository::addRecord(const Record& record) {
    Q_UNUSED(record);
    const Error err = ensureAllTableExist();
    if (err != Error::NoError) return err;
    /*
    recordId        INTEGER PRIMARY KEY AUTOINCREMENT,
    isIn            INTEGER NOT NULL CHECK(isIn IN (0, 1)), -- 1 进货，0 售出
    opeTime         TEXT NOT NULL,
    oper            TEXT NOT NULL DEFAULT '',
    obj             TEXT NOT NULL DEFAULT '',
    totalPrice      INTEGER NOT NULL DEFAULT 0,
    totalGrossProfit INTEGER NOT NULL DEFAULT 0
    */
    /*
    recordId INTEGER NOT NULL,
    itemId   INTEGER NOT NULL,
    quantity INTEGER NOT NULL CHECK(quantity > 0),

    PRIMARY KEY(recordId, itemId),
    FOREIGN KEY(recordId) REFERENCES records(recordId) ON DELETE CASCADE,
    FOREIGN KEY(itemId) REFERENCES items(itemId)
    */
    // TODO: 写入 records 和 record_items 表
    /*
    * 通过record形参得到其信息，将信息添加入record表后获取其获取到的id，然后通过items成员获取item.id和其数量补全联表
    */
    return Error::NotImplemented;
}

Repository::Error Repository::addItem(Item& item) {
    QFile file(kInsertItemResource);
    if (!file.open(QIODevice::ReadOnly | QIODevice::Text)) {
        qWarning() << "cannot open SQL resource:" << kInsertItemResource;
        return Error::SqlFileNotFound;
    }
    const QString sql = QString::fromUtf8(file.readAll()).trimmed();

    QSqlDatabase db = QSqlDatabase::database(databaseName);
    Error err = isDBExist(db);
    if (err != Error::NoError) return err;

    QSqlQuery query(db);
    auto sqls = sql.split(';', Qt::SkipEmptyParts);

    query.prepare(sqls[0].trimmed());
    query.addBindValue(item.getName());
    query.addBindValue(item.getType());
    query.addBindValue(item.getGenerateTime().toString(Qt::ISODate));
    query.addBindValue(item.getFadeTime().toString(Qt::ISODate));
    query.addBindValue(item.getInRepoTime().toString(Qt::ISODate));
    query.addBindValue(item.getOutRepoTime().toString(Qt::ISODate));
    query.addBindValue(item.isInRepo() ? 1 : 0);
    query.addBindValue(item.getSource());
    query.addBindValue(item.getGenerator());
    query.addBindValue(item.getCost());
    query.addBindValue(item.getPrice());
    query.addBindValue(item.getDealPrice());
    query.addBindValue(item.getMess());
    query.addBindValue(item.getQuality());
    query.addBindValue(item.getPreference());
    Material m = item.getMaterial();
    QJsonArray mArr;
    for (const QString& material : m.getMaterials()) {
        mArr.append(material);
    }
    const QString text = QString::fromUtf8(
        QJsonDocument(mArr).toJson(QJsonDocument::Compact)
    );
    query.addBindValue(text);
    query.addBindValue(static_cast<int>(m.getState()));
    query.addBindValue(m.flammable() ? 1 : 0);
    query.addBindValue(m.explosive() ? 1 : 0);
    query.addBindValue(m.toxic() ? 1 : 0);
    query.addBindValue(m.fragile() ? 1 : 0);

    if (!query.exec()) {
        qWarning() << "SQL execution failed:" << query.lastError().text();
        qWarning() << "statement:" << sqls[0].trimmed();
        return Error::SqlExecutionFailed;
    }
    item.setId(query.lastInsertId().toLongLong());

    return Error::NotImplemented;
}

Repository::Error Repository::isDBExist(const QSqlDatabase& db) {
    if (!QSqlDatabase::contains(databaseName)) {
        qWarning() << "连接" << databaseName << "不存在";
        return Error::DBNotExists;
    }
    if (!db.isValid()) {
        qWarning() << "连接无效";
        return Error::DBNotValid;
    }
    if (!db.isOpen()) {
        qWarning() << db.lastError().text();
        qWarning() << db.lastError().driverText();
        qWarning() << db.lastError().databaseText();
        return Error::CannotOpenDB;
    }
    return Error::NoError;
}

Repository::Error Repository::ensureAllTableExist(const QSqlDatabase& db) {
    QSqlQuery query(db);
    if (!query.exec("PRAGMA foreign_keys = ON")) {
        qWarning() << query.lastError().text();
        return Error::SqlExecutionFailed;
    }
    if (query.exec("PRAGMA foreign_keys") && query.next()) {
        // 检查是否开启外键
        qDebug() << "foreign_keys =" << query.value(0).toInt(); // 0 关闭，1 开启
    }

    return executeSqlResource(kCreateTableSqlResource, db);
}

Repository::Error Repository::ensureAllTableExist() {
    // 数据库文件及名字已存在，尝试自动打开
    QSqlDatabase db = QSqlDatabase::database(databaseName, true);
    // 检验是否真的存在
    Error err = isDBExist(db);
    if (err != Error::NoError) return err;

    return ensureAllTableExist(db);
}

Repository::Error Repository::executeSqlResource(QFile& file, const QSqlDatabase& db) {
    // 读出sql脚本内容
    const QString sql = QString::fromUtf8(file.readAll());
    QSqlQuery query(db);
    // 以分号split sql脚本内容
    for (const QString& statement : sql.split(';', Qt::SkipEmptyParts)) {
        const QString stmt = statement.trimmed();
        if (stmt.isEmpty()) continue;
        if (!query.exec(stmt)) {
            qWarning() << "SQL execution failed:" << query.lastError().text();
            qWarning() << "statement:" << stmt;
            return Error::SqlExecutionFailed;
        }
    }
    return Error::NoError;
}

Repository::Error Repository::executeSqlResource(const QString& resourcePath, const QSqlDatabase& db) {
    QFile file(resourcePath);
    if (!file.open(QIODevice::ReadOnly | QIODevice::Text)) {
        qWarning() << "cannot open SQL resource:" << resourcePath;
        return Error::SqlFileNotFound;
    }

    return executeSqlResource(file, db);
}

Repository::Error Repository::executeSqlResource(const QString& resourcePath) {
    QFile file(resourcePath);
    if (!file.open(QIODevice::ReadOnly | QIODevice::Text)) {
        qWarning() << "cannot open SQL resource:" << resourcePath;
        return Error::SqlFileNotFound;
    }

    QSqlDatabase db = QSqlDatabase::database(databaseName, true);
    Error err = isDBExist(db);
    if (err != Error::NoError) return err;

    return executeSqlResource(file, db);
}
