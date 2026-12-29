#include "Repository.h"

#include <QDebug>
#include <QFile>
#include <QSqlError>
#include <QSqlQuery>
#include <QStringList>
#include <QVariant>

namespace {
constexpr auto kCreateTableSqlResource = ":/MainWindow/createTable.sql";
}

Repository::Repository() {
    qDebug() << QSqlDatabase::drivers();
    if (!QSqlDatabase::isDriverAvailable("QSQLITE")) {
        qWarning() << "QSQLITE driver is not available";
        return;
    }

    QSqlDatabase db = QSqlDatabase::addDatabase("QSQLITE", databaseName);
    db.setDatabaseName(databasePath);
    if (!db.open()) {
        qWarning() << "open failed:" << db.lastError().text();
        return;
    }

    const Error err = ensureAllTableExist();
    if (err != Error::NoError) {
        qWarning() << "ensure tables failed, error code:" << static_cast<int>(err);
    }
}

Repository::Error Repository::addRecord(const Record& record) {
    Q_UNUSED(record);
    const Error err = ensureAllTableExist();
    if (err != Error::NoError) return err;

    // TODO: 写入 records 和 record_items 表；Record 目前还缺少读取字段的接口。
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

Repository::Error Repository::ensureAllTableExist() {
    QSqlDatabase db = QSqlDatabase::database(databaseName, true);
    Error err = isDBExist(db);
    if (err != Error::NoError) return err;

    QSqlQuery query(db);
    if (!query.exec("PRAGMA foreign_keys = ON")) {
        qWarning() << query.lastError().text();
        return Error::SqlExecutionFailed;
    }
    if (query.exec("PRAGMA foreign_keys") && query.next()) {
        qDebug() << "foreign_keys =" << query.value(0).toInt(); // 0 关闭，1 开启
    }

    return executeSqlResource(kCreateTableSqlResource);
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

    const QString sql = QString::fromUtf8(file.readAll());
    QSqlQuery query(db);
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
