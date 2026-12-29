#pragma once

#include <QSqlDatabase>
#include <QString>

#include "Record.h"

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

private:
    Error isDBExist(const QSqlDatabase& db);
    Error ensureAllTableExist();
    Error executeSqlResource(const QString& resourcePath);
};
