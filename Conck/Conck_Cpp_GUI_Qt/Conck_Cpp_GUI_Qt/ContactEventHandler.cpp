//
// Created by JokerChau on 2026/12/18.
//

#include "ContactEventHandler.h"

#include <QObject>
#include <QSqlDatabase>
#include <QSqlQuery>
#include <QSqlError>
#include <QDebug>

// 获取数据库地址并初始化filepath
ContactEventHandler::ContactEventHandler ( QString & filepath )
    :
    filepath ( filepath )
    {
        QSqlDatabase db = QSqlDatabase::addDatabase ( "QSQLITE" );
        db . setDatabaseName ( filepath );
        if ( ! db . open ( ) )
            {
                qWarning ( ) << "open" << filepath << "failed:" << db . lastError ( ) . text ( );
            }
    }

namespace
    {
        // 建立所有表；每条 CREATE 单独执行，SQLite 驱动不支持一次执行多条语句
        bool
            ensureSchema ( QSqlQuery & q )
            {
                const char * schema [ ] = {
                        "CREATE TABLE IF NOT EXISTS contacts ("
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        "name TEXT NOT NULL, "
                        "gender TEXT"
                        ")" ,

                        "CREATE TABLE IF NOT EXISTS numbers ("
                        "contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE, "
                        "position INTEGER NOT NULL, "
                        "value TEXT NOT NULL, "
                        "PRIMARY KEY (contact_id, position)"
                        ")" ,

                        "CREATE TABLE IF NOT EXISTS emails ("
                        "contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE, "
                        "position INTEGER NOT NULL, "
                        "value TEXT NOT NULL, "
                        "PRIMARY KEY (contact_id, position)"
                        ")" ,

                        "CREATE TABLE IF NOT EXISTS addresses ("
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        "value TEXT NOT NULL UNIQUE"
                        ")" ,

                        "CREATE TABLE IF NOT EXISTS contact_addresses ("
                        "contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE, "
                        "address_id INTEGER NOT NULL REFERENCES addresses(id) ON DELETE CASCADE, "
                        "PRIMARY KEY (contact_id, address_id)"
                        ")" ,

                        "CREATE TABLE IF NOT EXISTS group_names ("
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        "name TEXT NOT NULL UNIQUE"
                        ")" ,

                        "CREATE TABLE IF NOT EXISTS contact_groups ("
                        "contact_id INTEGER NOT NULL REFERENCES contacts(id) ON DELETE CASCADE, "
                        "group_id INTEGER NOT NULL REFERENCES group_names(id) ON DELETE CASCADE, "
                        "PRIMARY KEY (contact_id, group_id)"
                        ")" ,
                    };

                for ( const char * sql : schema )
                    {
                        if ( ! q . exec ( sql ) )
                            {
                                qWarning ( ) << "create table failed:" << q . lastError ( ) . text ( );
                                return false;
                            }
                    }
                return true;
            }

        // 取共享表（addresses / group_names）中的 id，没有就插入
        bool
            sharedId
            (
                QSqlQuery &     insertQuery ,
                QSqlQuery &     findQuery ,
                const char *    valueSql ,
                const char *    findSql ,
                const QString & value ,
                qlonglong &     outId
                )
            {
                insertQuery . prepare ( valueSql );
                insertQuery . bindValue ( 0 , value );
                if ( ! insertQuery . exec ( ) )
                    {
                        qWarning ( ) << "insert shared value failed:" << insertQuery . lastError ( ) . text ( );
                        return false;
                    }

                findQuery . prepare ( findSql );
                findQuery . bindValue ( 0 , value );
                if ( ! findQuery . exec ( ) || ! findQuery . next ( ) )
                    {
                        qWarning ( ) << "find shared value failed:" << findQuery . lastError ( ) . text ( );
                        return false;
                    }
                outId = findQuery . value ( 0 ) . toLongLong ( );
                findQuery . finish ( );
                return true;
            }
    }

bool
    ContactEventHandler::saveContact
    (
        QString &           name ,
        const QStringList & numbers ,
        bool                careGender ,
        bool                male ,
        const QStringList & addresses ,
        const QStringList & emails ,
        const QStringList & groups
        )
    {
        const QString trimmedName = name . trimmed ( );
        if ( trimmedName . isEmpty ( ) )
            {
                qWarning ( ) << "contact name is empty";
                return false;
            }

        QSqlDatabase db = QSqlDatabase::database ( );
        if ( ! db . isOpen ( ) )
            {
                qWarning ( ) << "database is not open";
                return false;
            }

        QSqlQuery q ( db );

        // 外键默认关闭；级联删除依赖它，需要在事务外打开
        if ( ! q . exec ( "PRAGMA foreign_keys = ON" ) )
            {
                qWarning ( ) << q . lastError ( ) . text ( );
                return false;
            }
        if ( ! ensureSchema ( q ) )
            {
                return false;
            }

        if ( ! db . transaction ( ) )
            {
                qWarning ( ) << "begin transaction failed:" << db . lastError ( ) . text ( );
                return false;
            }

        auto fail = [ & ] ( const char * message )
            {
                qWarning ( ) << message << ( q . lastError ( ) . text ( ) );
                db . rollback ( );
            };

        // 主表
        q . prepare ( "INSERT INTO contacts (name, gender) VALUES (?, ?)" );
        q . bindValue ( 0 , trimmedName );
        if ( careGender )
            {
                q . bindValue
                    (
                     1 ,
                     male ?
                         QStringLiteral ( "男" ) :
                         QStringLiteral ( "女" )
                    );
            }
        else
            {
                q . bindValue ( 1 , QVariant ( ) );   // 不需要性别时存 NULL
            }
        if ( ! q . exec ( ) )
            {
                fail ( "insert contact failed:" );
                return false;
            }
        const qlonglong contactId = q . lastInsertId ( ) . toLongLong ( );

        // 电话号码：一人多个，按输入顺序存
        QSqlQuery insertNumber ( db );
        insertNumber . prepare ( "INSERT INTO numbers (contact_id, position, value) VALUES (?, ?, ?)" );
        int position = 0;
        for ( const QString & raw : numbers )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                insertNumber . bindValue ( 0 , contactId );
                insertNumber . bindValue ( 1 , position ++ );
                insertNumber . bindValue ( 2 , value );
                if ( ! insertNumber . exec ( ) )
                    {
                        fail ( "insert number failed:" );
                        return false;
                    }
            }

        // 邮箱：一人多个
        QSqlQuery insertEmail ( db );
        insertEmail . prepare ( "INSERT INTO emails (contact_id, position, value) VALUES (?, ?, ?)" );
        position = 0;
        for ( const QString & raw : emails )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                insertEmail . bindValue ( 0 , contactId );
                insertEmail . bindValue ( 1 , position ++ );
                insertEmail . bindValue ( 2 , value );
                if ( ! insertEmail . exec ( ) )
                    {
                        fail ( "insert email failed:" );
                        return false;
                    }
            }

        // 地址：多个联系人共享同一条，通过 contact_addresses 关联
        QSqlQuery insertAddress ( db );
        QSqlQuery findAddress ( db );
        QSqlQuery attachAddress ( db );
        attachAddress . prepare
            ( "INSERT OR IGNORE INTO contact_addresses (contact_id, address_id) VALUES (?, ?)" );
        for ( const QString & raw : addresses )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                qlonglong addressId = 0;
                if ( ! sharedId
                    (
                     insertAddress ,
                     findAddress ,
                     "INSERT OR IGNORE INTO addresses (value) VALUES (?)" ,
                     "SELECT id FROM addresses WHERE value = ?" ,
                     value ,
                     addressId
                    ) )
                    {
                        db . rollback ( );
                        return false;
                    }
                attachAddress . bindValue ( 0 , contactId );
                attachAddress . bindValue ( 1 , addressId );
                if ( ! attachAddress . exec ( ) )
                    {
                        fail ( "attach address failed:" );
                        return false;
                    }
            }

        // 分组：同上，共享 + 关联
        QSqlQuery insertGroup ( db );
        QSqlQuery findGroup ( db );
        QSqlQuery attachGroup ( db );
        attachGroup . prepare
            ( "INSERT OR IGNORE INTO contact_groups (contact_id, group_id) VALUES (?, ?)" );
        for ( const QString & raw : groups )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                qlonglong groupId = 0;
                if ( ! sharedId
                    (
                     insertGroup ,
                     findGroup ,
                     "INSERT OR IGNORE INTO group_names (name) VALUES (?)" ,
                     "SELECT id FROM group_names WHERE name = ?" ,
                     value ,
                     groupId
                    ) )
                    {
                        db . rollback ( );
                        return false;
                    }
                attachGroup . bindValue ( 0 , contactId );
                attachGroup . bindValue ( 1 , groupId );
                if ( ! attachGroup . exec ( ) )
                    {
                        fail ( "attach group failed:" );
                        return false;
                    }
            }

        if ( ! db . commit ( ) )
            {
                qWarning ( ) << "commit failed:" << db . lastError ( ) . text ( );
                db . rollback ( );
                return false;
            }
        return true;
    }

bool
    ContactEventHandler::saveContact ( Contact & contact )
    {
        bool careGender = false;
        bool male       = true;
        if ( contact . gender != "" )
            {
                careGender = true;
                if ( contact . gender == QObject::tr ( "女" ) )
                    male = false;
            }
        return saveContact
            (
             contact . name ,
             contact . numbers ,
             careGender ,
             male ,
             contact . addresses ,
             contact . emails ,
             contact . groups
            );
    }

bool
    ContactEventHandler::deleteContact ( qlonglong id )
    {
        QSqlDatabase db = QSqlDatabase::database ( );
        if ( ! db . isOpen ( ) )
            {
                qWarning ( ) << "database is not open";
                return false;
            }

        QSqlQuery q ( db );
        if ( ! q . exec ( "PRAGMA foreign_keys = ON" ) )
            {
                qWarning ( ) << q . lastError ( ) . text ( );
                return false;
            }
        if ( ! q . prepare ( "DELETE FROM contacts WHERE id = ?" ) )
            {
                qWarning ( ) << q . lastError ( ) . text ( );
                return false;
            }
        q . bindValue ( 0 , id );
        if ( ! q . exec ( ) )
            {
                qWarning ( ) << q . lastError ( ) . text ( );
                return false;
            }
        if ( q . numRowsAffected ( ) <= 0 )
            {
                qWarning ( ) << "contact not found:" << id;
                return false;
            }
        return true;
    }

bool
    ContactEventHandler::updateContact ( Contact & contact )
    {
        const QString trimmedName = contact . name . trimmed ( );
        if ( trimmedName . isEmpty ( ) )
            {
                qWarning ( ) << "contact name is empty";
                return false;
            }

        QSqlDatabase db = QSqlDatabase::database ( );
        if ( ! db . isOpen ( ) )
            {
                qWarning ( ) << "database is not open";
                return false;
            }

        QSqlQuery q ( db );
        if ( ! q . exec ( "PRAGMA foreign_keys = ON" ) )
            {
                qWarning ( ) << q . lastError ( ) . text ( );
                return false;
            }
        if ( ! db . transaction ( ) )
            {
                qWarning ( ) << "begin transaction failed:" << db . lastError ( ) . text ( );
                return false;
            }

        auto rollbackFail = [ & ] ( const char * message , const QSqlError & error )
            {
                qWarning ( ) << message << error . text ( );
                db . rollback ( );
            };

        // 主表
        if ( ! q . prepare ( "UPDATE contacts SET name = ?, gender = ? WHERE id = ?" ) )
            {
                rollbackFail ( "prepare update contact failed:" , q . lastError ( ) );
                return false;
            }
        q . bindValue ( 0 , trimmedName );
        if ( contact . gender . isEmpty ( ) )
            {
                q . bindValue ( 1 , QVariant ( ) );
            }
        else
            {
                q . bindValue ( 1 , contact . gender );
            }
        q . bindValue ( 2 , contact . id );
        if ( ! q . exec ( ) )
            {
                rollbackFail ( "update contact failed:" , q . lastError ( ) );
                return false;
            }
        if ( q . numRowsAffected ( ) <= 0 )
            {
                qWarning ( ) << "contact not found:" << contact . id;
                db . rollback ( );
                return false;
            }

        // 号码：先全删，再按新顺序插
        q . prepare ( "DELETE FROM numbers WHERE contact_id = ?" );
        q . bindValue ( 0 , contact . id );
        if ( ! q . exec ( ) )
            {
                rollbackFail ( "delete numbers failed:" , q . lastError ( ) );
                return false;
            }
        QSqlQuery insertNumber ( db );
        insertNumber . prepare ( "INSERT INTO numbers (contact_id, position, value) VALUES (?, ?, ?)" );
        int position = 0;
        for ( const QString & raw : contact . numbers )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                insertNumber . bindValue ( 0 , contact . id );
                insertNumber . bindValue ( 1 , position ++ );
                insertNumber . bindValue ( 2 , value );
                if ( ! insertNumber . exec ( ) )
                    {
                        rollbackFail ( "update number failed:" , insertNumber . lastError ( ) );
                        return false;
                    }
            }

        // 邮箱：同上
        q . prepare ( "DELETE FROM emails WHERE contact_id = ?" );
        q . bindValue ( 0 , contact . id );
        if ( ! q . exec ( ) )
            {
                rollbackFail ( "delete emails failed:" , q . lastError ( ) );
                return false;
            }
        QSqlQuery insertEmail ( db );
        insertEmail . prepare ( "INSERT INTO emails (contact_id, position, value) VALUES (?, ?, ?)" );
        position = 0;
        for ( const QString & raw : contact . emails )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                insertEmail . bindValue ( 0 , contact . id );
                insertEmail . bindValue ( 1 , position ++ );
                insertEmail . bindValue ( 2 , value );
                if ( ! insertEmail . exec ( ) )
                    {
                        rollbackFail ( "update email failed:" , insertEmail . lastError ( ) );
                        return false;
                    }
            }

        // 地址：删掉旧关联，再按新列表重新建关联（共享的 addresses 行仍留着）
        q . prepare ( "DELETE FROM contact_addresses WHERE contact_id = ?" );
        q . bindValue ( 0 , contact . id );
        if ( ! q . exec ( ) )
            {
                rollbackFail ( "delete contact_addresses failed:" , q . lastError ( ) );
                return false;
            }
        QSqlQuery insertAddress ( db );
        QSqlQuery findAddress ( db );
        QSqlQuery attachAddress ( db );
        attachAddress . prepare
            ( "INSERT OR IGNORE INTO contact_addresses (contact_id, address_id) VALUES (?, ?)" );
        for ( const QString & raw : contact . addresses )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                qlonglong addressId = 0;
                if ( ! sharedId
                    (
                     insertAddress ,
                     findAddress ,
                     "INSERT OR IGNORE INTO addresses (value) VALUES (?)" ,
                     "SELECT id FROM addresses WHERE value = ?" ,
                     value ,
                     addressId
                    ) )
                    {
                        db . rollback ( );
                        return false;
                    }
                attachAddress . bindValue ( 0 , contact . id );
                attachAddress . bindValue ( 1 , addressId );
                if ( ! attachAddress . exec ( ) )
                    {
                        rollbackFail ( "update address link failed:" , attachAddress . lastError ( ) );
                        return false;
                    }
            }

        // 分组：同上
        q . prepare ( "DELETE FROM contact_groups WHERE contact_id = ?" );
        q . bindValue ( 0 , contact . id );
        if ( ! q . exec ( ) )
            {
                rollbackFail ( "delete contact_groups failed:" , q . lastError ( ) );
                return false;
            }
        QSqlQuery insertGroup ( db );
        QSqlQuery findGroup ( db );
        QSqlQuery attachGroup ( db );
        attachGroup . prepare
            ( "INSERT OR IGNORE INTO contact_groups (contact_id, group_id) VALUES (?, ?)" );
        for ( const QString & raw : contact . groups )
            {
                const QString value = raw . trimmed ( );
                if ( value . isEmpty ( ) )
                    {
                        continue;
                    }
                qlonglong groupId = 0;
                if ( ! sharedId
                    (
                     insertGroup ,
                     findGroup ,
                     "INSERT OR IGNORE INTO group_names (name) VALUES (?)" ,
                     "SELECT id FROM group_names WHERE name = ?" ,
                     value ,
                     groupId
                    ) )
                    {
                        db . rollback ( );
                        return false;
                    }
                attachGroup . bindValue ( 0 , contact . id );
                attachGroup . bindValue ( 1 , groupId );
                if ( ! attachGroup . exec ( ) )
                    {
                        rollbackFail ( "update group link failed:" , attachGroup . lastError ( ) );
                        return false;
                    }
            }

        if ( ! db . commit ( ) )
            {
                qWarning ( ) << "commit failed:" << db . lastError ( ) . text ( );
                db . rollback ( );
                return false;
            }
        return true;
    }

namespace
    {
        // 把用户输入转成 LIKE 模式，并转义通配符（\ % _）
        QString
            makeLikePattern ( const QString & keyword )
            {
                QString escaped = keyword;
                escaped . replace ( '\\' , "\\\\" );
                escaped . replace ( '%' , "\\%" );
                escaped . replace ( '_' , "\\_" );
                return "%" + escaped + "%";
            }
    }

QList < Contact > // 当数据库打开失败时返回空列表
    ContactEventHandler::loadContacts ( const QString & keyword )
    {
        QList < Contact > contacts;

        QSqlDatabase db = QSqlDatabase::database ( );
        if ( ! db . isOpen ( ) )
            {
                qWarning ( ) << "database is not open";
                return contacts;
            }

        // 字符串去皮
        const QString trimmed = keyword . trimmed ( );

        // 模糊匹配所有联系人信息和输入的信息，若输入为空则视作全量匹配
        QString sql = "SELECT c.id, c.name, c.gender FROM contacts c ";
        if ( ! trimmed . isEmpty ( ) )
            {
                sql +=
                    "WHERE c.name LIKE ? ESCAPE '\\' "
                    "OR c.gender LIKE ? ESCAPE '\\' "
                    "OR EXISTS (SELECT 1 FROM numbers n "
                    "           WHERE n.contact_id = c.id AND n.value LIKE ? ESCAPE '\\') "
                    "OR EXISTS (SELECT 1 FROM emails e "
                    "           WHERE e.contact_id = c.id AND e.value LIKE ? ESCAPE '\\') "
                    "OR EXISTS (SELECT 1 FROM contact_addresses ca "
                    "           JOIN addresses a ON a.id = ca.address_id "
                    "           WHERE ca.contact_id = c.id AND a.value LIKE ? ESCAPE '\\') "
                    "OR EXISTS (SELECT 1 FROM contact_groups cg "
                    "           JOIN group_names g ON g.id = cg.group_id "
                    "           WHERE cg.contact_id = c.id AND g.name LIKE ? ESCAPE '\\') ";
            }
        sql += "ORDER BY c.id";

        QSqlQuery query ( db );
        if ( ! query . prepare ( sql ) )
            {
                qWarning ( ) << "prepare load contacts failed:" << query . lastError ( ) . text ( );
                return contacts;
            }
        if ( ! trimmed . isEmpty ( ) )
            {
                const QString pattern = makeLikePattern ( trimmed );
                for ( int i = 0 ; i < 6 ; ++ i )
                    {
                        query . bindValue ( i , pattern );
                    }
            }
        if ( ! query . exec ( ) )
            {
                qWarning ( ) << "load contacts failed:" << query . lastError ( ) . text ( );
                return contacts;
            }

        while ( query . next ( ) )
            {
                Contact contact;
                contact . id        = query . value ( 0 ) . toLongLong ( );
                contact . name      = query . value ( 1 ) . toString ( );
                contact . gender    = query . value ( 2 ) . toString ( );
                contact . gridIndex = static_cast < std::size_t > ( contacts . size ( ) );
                contacts . append ( contact );
            }
        query . finish ( );

        // 准备好各子表的查询，按联系人逐个取
        QSqlQuery numberQuery ( db );
        QSqlQuery emailQuery ( db );
        QSqlQuery addressQuery ( db );
        QSqlQuery groupQuery ( db );

        const bool prepared =
            numberQuery . prepare
            ( "SELECT value FROM numbers WHERE contact_id = ? ORDER BY position" ) &&
            emailQuery . prepare
            ( "SELECT value FROM emails WHERE contact_id = ? ORDER BY position" ) &&
            addressQuery . prepare
            (
             "SELECT a.value FROM contact_addresses ca "
             "JOIN addresses a ON a.id = ca.address_id "
             "WHERE ca.contact_id = ? ORDER BY ca.rowid"
            ) &&
            groupQuery . prepare
            (
             "SELECT g.name FROM contact_groups cg "
             "JOIN group_names g ON g.id = cg.group_id "
             "WHERE cg.contact_id = ? ORDER BY cg.rowid"
            );

        if ( ! prepared )
            {
                qWarning ( ) << "prepare child queries failed";
                return contacts;
            }

        auto loadValues = [ ] ( QSqlQuery & q , qlonglong id , QStringList & target )
            {
                q . bindValue ( 0 , id );
                if ( ! q . exec ( ) )
                    {
                        qWarning ( ) << "load child values failed:" << q . lastError ( ) . text ( );
                        return;
                    }
                while ( q . next ( ) )
                    {
                        target << q . value ( 0 ) . toString ( );
                    }
                q . finish ( );
            };

        for ( Contact & contact : contacts )
            {
                loadValues ( numberQuery , contact . id , contact . numbers );
                loadValues ( emailQuery , contact . id , contact . emails );
                loadValues ( addressQuery , contact . id , contact . addresses );
                loadValues ( groupQuery , contact . id , contact . groups );
            }

        return contacts;
    }
