#include "Repository.h"
#include <QSqlQuery>
#include <QSqlError>
#include <QVariant>

Repository::Repository ( ) {
	qDebug ( ) << QSqlDatabase::drivers ( ); // 应包含 "QSQLITE"
	qDebug ( ) << QSqlDatabase::isDriverAvailable ( "QSQLITE" );

	QSqlDatabase db = QSqlDatabase::addDatabase ( "QSQLITE" , databaseName );
	db.setDatabaseName ( databasePath );
	if ( !db.open ( ) ) {
		qWarning ( ) << "open failed:" << db.lastError ( ).text ( );
		return;
	}

	ensureAllTableExist ( );
}


Repository::Error Repository::addRecord ( const Record& record ) {
	Error err = ensureAllTableExist ( );
	// TODO: 检测是否出错，添加记录
}

Repository::Error Repository::isDBExist ( const QSqlDatabase& db ) {
	if ( !QSqlDatabase::contains ( databaseName ) ) {
		qWarning ( ) << "连接 " << databaseName << "不存在";
		return Repository::Error::DBNotExists;
	}
	else {
		if ( !db.isValid ( ) ) {
			qWarning ( ) << "连接无效";
			return Repository::Error::DBNotValid;
		}
		else if ( !db.isOpen ( ) ) {
			qWarning ( ) << db.lastError ( ).text ( );
			qWarning ( ) << db.lastError ( ).driverText ( );
			qWarning ( ) << db.lastError ( ).databaseText ( );
			return Repository::Error::CannotOpenDB;
		}
	}
}

Repository::Error Repository::ensureAllTableExist ( ) {
	QSqlDatabase db = QSqlDatabase::database ( databaseName , true );
	Error err = isDBExist ( db );
	if ( err == Repository::Error::NoError ) {
		QSqlQuery query ( db );
		if ( !query.exec ( "PRAGMA foreign_keys = ON" ) ) {
			qWarning ( ) << query.lastError ( ).text ( );
		}
		if ( query.exec ( "PRAGMA foreign_keys" ) && query.next ( ) ) {
			qDebug ( ) << "foreign_keys =" << query.value ( 0 ).toInt ( ); // 0 关闭，1 开启
		}
		if ( !query.exec ( createItemsTable ) ) qWarning ( ) << query.lastError ( ).text ( );
		if ( !query.exec ( createRecordsTable ) ) qWarning ( ) << query.lastError ( ).text ( );
		if ( !query.exec ( createRecord_itemsTable ) ) qWarning ( ) << query.lastError ( ).text ( );
	}
	else {
		return err;
	}
}

Repository::Error Repository::ensureRecordsTableExist ( ) {
	QSqlDatabase db = QSqlDatabase::database ( databaseName , true );
	Error err = isDBExist ( db );
	if ( err == Repository::Error::NoError ) {
		QSqlQuery query ( db );
		if ( !query.exec ( "PRAGMA foreign_keys = ON" ) ) {
			qWarning ( ) << query.lastError ( ).text ( );
		}
		if ( query.exec ( "PRAGMA foreign_keys" ) && query.next ( ) ) {
			qDebug ( ) << "foreign_keys =" << query.value ( 0 ).toInt ( ); // 0 关闭，1 开启
		}
		if ( !query.exec ( createRecordsTable ) ) qWarning ( ) << query.lastError ( ).text ( );
	}
	else {
		return err;
	}
}

Repository::Error Repository::ensureItemstableExist ( ) {
	QSqlDatabase db = QSqlDatabase::database ( databaseName , true );
	Error err = isDBExist ( db );
	if ( err == Repository::Error::NoError ) {
		QSqlQuery query ( db );
		if ( !query.exec ( "PRAGMA foreign_keys = ON" ) ) {
			qWarning ( ) << query.lastError ( ).text ( );
		}
		if ( query.exec ( "PRAGMA foreign_keys" ) && query.next ( ) ) {
			qDebug ( ) << "foreign_keys =" << query.value ( 0 ).toInt ( ); // 0 关闭，1 开启
		}
		if ( !query.exec ( createItemsTable ) ) qWarning ( ) << query.lastError ( ).text ( );
	}
	else {
		return err;
	}
}

Repository::Error Repository::ensureRecord_itemsTableExist ( ) {
	QSqlDatabase db = QSqlDatabase::database ( databaseName , true );
	Error err = isDBExist ( db );
	if ( err == Repository::Error::NoError ) {
		QSqlQuery query ( db );
		if ( !query.exec ( "PRAGMA foreign_keys = ON" ) ) {
			qWarning ( ) << query.lastError ( ).text ( );
		}
		if ( query.exec ( "PRAGMA foreign_keys" ) && query.next ( ) ) {
			qDebug ( ) << "foreign_keys =" << query.value ( 0 ).toInt ( ); // 0 关闭，1 开启
		}
		if ( !query.exec ( createRecord_itemsTable ) ) qWarning ( ) << query.lastError ( ).text ( );
	}
	else {
		return err;
	}
}