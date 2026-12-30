#pragma once

#include <QSqlDatabase>
#include <QString>
#include <QFile>

#include "Record.h"
#include "Item.h"

class Repository {
    const QString databaseName = QStringLiteral("ledger");
    const QString databasePath = QStringLiteral("ledger.db");

public:
    enum class Error {
        NoError,
        DBNotExists,
        DBNotValid,
        CannotOpenDB,
        SqlFileNotFound,
        SqlExecutionFailed,
        NotImplemented,
    };

    Repository();

    Error addRecord(const Record& record);

    Error addItem(Item& item);

private:
    Error isDBExist(const QSqlDatabase& db);
    Error ensureAllTableExist(const QSqlDatabase& db);
    Error ensureAllTableExist();
    Error executeSqlResource(QFile& file, const QSqlDatabase& db);
    Error executeSqlResource(const QString& resourcePath, const QSqlDatabase& db);
    Error executeSqlResource(const QString& resourcePath);
};
