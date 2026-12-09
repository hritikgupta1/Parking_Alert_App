package com.hritik.parkingalert.data;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ParkingDao_Impl implements ParkingDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ParkingRelation> __insertionAdapterOfParkingRelation;

  private final SharedSQLiteStatement __preparedStmtOfExpireOld;

  private final SharedSQLiteStatement __preparedStmtOfCloseRelation;

  public ParkingDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfParkingRelation = new EntityInsertionAdapter<ParkingRelation>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `parking_relations` (`id`,`blockingPlate`,`blockedPlate`,`photoText`,`createdAt`,`expiresAt`,`active`) VALUES (nullif(?, 0),?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ParkingRelation entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getBlockingPlate());
        statement.bindString(3, entity.getBlockedPlate());
        statement.bindString(4, entity.getPhotoText());
        statement.bindLong(5, entity.getCreatedAt());
        statement.bindLong(6, entity.getExpiresAt());
        final int _tmp = entity.getActive() ? 1 : 0;
        statement.bindLong(7, _tmp);
      }
    };
    this.__preparedStmtOfExpireOld = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE parking_relations SET active = 0 WHERE expiresAt <= ?";
        return _query;
      }
    };
    this.__preparedStmtOfCloseRelation = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE parking_relations SET active = 0 WHERE id = ?";
        return _query;
      }
    };
  }

  @Override
  public Object insertRelation(final ParkingRelation relation,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfParkingRelation.insertAndReturnId(relation);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object expireOld(final long now, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfExpireOld.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, now);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfExpireOld.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object closeRelation(final long id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfCloseRelation.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfCloseRelation.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ParkingRelation>> observeActiveRelations(final long now) {
    final String _sql = "SELECT * FROM parking_relations WHERE active = 1 AND expiresAt > ? ORDER BY createdAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, now);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"parking_relations"}, new Callable<List<ParkingRelation>>() {
      @Override
      @NonNull
      public List<ParkingRelation> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfBlockingPlate = CursorUtil.getColumnIndexOrThrow(_cursor, "blockingPlate");
          final int _cursorIndexOfBlockedPlate = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedPlate");
          final int _cursorIndexOfPhotoText = CursorUtil.getColumnIndexOrThrow(_cursor, "photoText");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfExpiresAt = CursorUtil.getColumnIndexOrThrow(_cursor, "expiresAt");
          final int _cursorIndexOfActive = CursorUtil.getColumnIndexOrThrow(_cursor, "active");
          final List<ParkingRelation> _result = new ArrayList<ParkingRelation>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ParkingRelation _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpBlockingPlate;
            _tmpBlockingPlate = _cursor.getString(_cursorIndexOfBlockingPlate);
            final String _tmpBlockedPlate;
            _tmpBlockedPlate = _cursor.getString(_cursorIndexOfBlockedPlate);
            final String _tmpPhotoText;
            _tmpPhotoText = _cursor.getString(_cursorIndexOfPhotoText);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpExpiresAt;
            _tmpExpiresAt = _cursor.getLong(_cursorIndexOfExpiresAt);
            final boolean _tmpActive;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfActive);
            _tmpActive = _tmp != 0;
            _item = new ParkingRelation(_tmpId,_tmpBlockingPlate,_tmpBlockedPlate,_tmpPhotoText,_tmpCreatedAt,_tmpExpiresAt,_tmpActive);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object blockersFor(final String plate, final long now,
      final Continuation<? super List<ParkingRelation>> $completion) {
    final String _sql = "SELECT * FROM parking_relations WHERE active = 1 AND expiresAt > ? AND UPPER(blockedPlate) = UPPER(?)";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 2);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, now);
    _argIndex = 2;
    _statement.bindString(_argIndex, plate);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ParkingRelation>>() {
      @Override
      @NonNull
      public List<ParkingRelation> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfBlockingPlate = CursorUtil.getColumnIndexOrThrow(_cursor, "blockingPlate");
          final int _cursorIndexOfBlockedPlate = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedPlate");
          final int _cursorIndexOfPhotoText = CursorUtil.getColumnIndexOrThrow(_cursor, "photoText");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfExpiresAt = CursorUtil.getColumnIndexOrThrow(_cursor, "expiresAt");
          final int _cursorIndexOfActive = CursorUtil.getColumnIndexOrThrow(_cursor, "active");
          final List<ParkingRelation> _result = new ArrayList<ParkingRelation>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ParkingRelation _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpBlockingPlate;
            _tmpBlockingPlate = _cursor.getString(_cursorIndexOfBlockingPlate);
            final String _tmpBlockedPlate;
            _tmpBlockedPlate = _cursor.getString(_cursorIndexOfBlockedPlate);
            final String _tmpPhotoText;
            _tmpPhotoText = _cursor.getString(_cursorIndexOfPhotoText);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpExpiresAt;
            _tmpExpiresAt = _cursor.getLong(_cursorIndexOfExpiresAt);
            final boolean _tmpActive;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfActive);
            _tmpActive = _tmp != 0;
            _item = new ParkingRelation(_tmpId,_tmpBlockingPlate,_tmpBlockedPlate,_tmpPhotoText,_tmpCreatedAt,_tmpExpiresAt,_tmpActive);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object blockedByMe(final String plate, final long now,
      final Continuation<? super List<ParkingRelation>> $completion) {
    final String _sql = "SELECT * FROM parking_relations WHERE active = 1 AND expiresAt > ? AND UPPER(blockingPlate) = UPPER(?)";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 2);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, now);
    _argIndex = 2;
    _statement.bindString(_argIndex, plate);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ParkingRelation>>() {
      @Override
      @NonNull
      public List<ParkingRelation> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfBlockingPlate = CursorUtil.getColumnIndexOrThrow(_cursor, "blockingPlate");
          final int _cursorIndexOfBlockedPlate = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedPlate");
          final int _cursorIndexOfPhotoText = CursorUtil.getColumnIndexOrThrow(_cursor, "photoText");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfExpiresAt = CursorUtil.getColumnIndexOrThrow(_cursor, "expiresAt");
          final int _cursorIndexOfActive = CursorUtil.getColumnIndexOrThrow(_cursor, "active");
          final List<ParkingRelation> _result = new ArrayList<ParkingRelation>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ParkingRelation _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpBlockingPlate;
            _tmpBlockingPlate = _cursor.getString(_cursorIndexOfBlockingPlate);
            final String _tmpBlockedPlate;
            _tmpBlockedPlate = _cursor.getString(_cursorIndexOfBlockedPlate);
            final String _tmpPhotoText;
            _tmpPhotoText = _cursor.getString(_cursorIndexOfPhotoText);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpExpiresAt;
            _tmpExpiresAt = _cursor.getLong(_cursorIndexOfExpiresAt);
            final boolean _tmpActive;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfActive);
            _tmpActive = _tmp != 0;
            _item = new ParkingRelation(_tmpId,_tmpBlockingPlate,_tmpBlockedPlate,_tmpPhotoText,_tmpCreatedAt,_tmpExpiresAt,_tmpActive);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
