
const KEY_EDITABLE      = 'edusheets.editable';
const KEY_BINDING_ID    = 'edusheets.bindingId';
const KEY_ROW_ID        = 'edusheets.rowId';
const KEY_DATA_TYPE     = 'edusheets.dataType';
const KEY_OPTIONS       = 'edusheets.options';
const KEY_MIN           = 'edusheets.minValue';
const KEY_MAX           = 'edusheets.maxValue';
const KEY_ATTEMPT_INDEX = 'edusheets.attemptIndex';
const KEY_MAX_ATTEMPTS  = 'edusheets.maxAttempts';
const KEY_HEADER_ROWS   = 'edusheets.headerRowCount';
const KEY_STRUCTURAL    = 'edusheets.structuralRowIndices';
const KEY_NON_EDITABLE_COLS = 'edusheets.nonEditableColumns';

var _dmCache = null;

function getDmCache() {
  if (_dmCache === null) {
    try {
      _dmCache = SpreadsheetApp.getActiveSpreadsheet()
        .createDeveloperMetadataFinder()
        .find();
    } catch (err) {
      console.error('EduSheets: failed to load DeveloperMetadata: ' + err);
      _dmCache = [];
    }
  }
  return _dmCache;
}

function onEdit(e) {
  _dmCache = null;
  try {
    if (!e || !e.range) return;
    var range     = e.range;
    var row       = range.getRow();
    var col       = range.getColumn();
    var sheet     = range.getSheet();
    var sheetName = sheet.getName();

    var frozenRows = sheet.getFrozenRows();
    if (frozenRows > 0 && row <= frozenRows) {
      if (row < frozenRows) {
        revert(range, e);
        return;
      }
      try {
        var validation = range.getDataValidation();
        if (!validation ||
            validation.getCriteriaType() !== SpreadsheetApp.DataValidationCriteria.DATE_IS_VALID_DATE) {
          revert(range, e);
          return;
        }
      } catch (_ignored) {
        revert(range, e);
        return;
      }
    }

    if (row > frozenRows) {
      var headerRowsDm = findDmOnSheet(sheetName, KEY_HEADER_ROWS);
      if (headerRowsDm) {
        var headerRowCount = parseInt(headerRowsDm.getMetadataValue(), 10);
        if (!isNaN(headerRowCount) && row <= headerRowCount) {
          revert(range, e);
          return;
        }
      }
    }

    var structDm = findDmOnSheet(sheetName, KEY_STRUCTURAL);
    if (structDm) {
      try {
        var structRows = JSON.parse(structDm.getMetadataValue());
        if (Array.isArray(structRows) && structRows.indexOf(row) !== -1) {
          revert(range, e);
          return;
        }
      } catch (_ignored) {}
    }

    var nonEditDm = findDmOnSheet(sheetName, KEY_NON_EDITABLE_COLS);
    if (nonEditDm) {
      try {
        var nonEditCols = JSON.parse(nonEditDm.getMetadataValue());
        if (Array.isArray(nonEditCols) && nonEditCols.indexOf(col) !== -1) {
          revert(range, e);
          return;
        }
      } catch (_e2) {}
    }
    var editableDm = findDmOnColumn(sheetName, col, KEY_EDITABLE);
    if (editableDm && editableDm.getMetadataValue() === 'false') {
      revert(range, e);
      return;
    }

    var attemptIdxDm = findDmOnRow(sheetName, row, KEY_ATTEMPT_INDEX);
    if (attemptIdxDm) {
      var attemptIdx    = parseInt(attemptIdxDm.getMetadataValue(), 10);
      var maxAttemptsDm = findDmOnColumn(sheetName, col, KEY_MAX_ATTEMPTS);
      if (maxAttemptsDm) {
        var maxAttempts = parseInt(maxAttemptsDm.getMetadataValue(), 10);
        if (!isNaN(attemptIdx) && !isNaN(maxAttempts) && attemptIdx > maxAttempts) {
          revert(range, e);
          return;
        }
      }
    }

    var value = e.value;
    if (value === undefined || value === '') return;

    var dataType = getDmValue(sheetName, col, KEY_DATA_TYPE) || 'STRING';
    if (!validateByType(dataType, value, sheetName, col)) {
      revert(range, e);
    }
  } catch (err) {
    console.error('EduSheets onEdit error: ' + err);
  }
}

function revert(range, e) {
  if (e.oldValue === undefined || e.oldValue === null) {
    range.clearContent();
  } else {
    range.setValue(e.oldValue);
  }
}

function findDmOnColumn(sheetName, col, key) {
  try {
    var dms = getDmCache();
    for (var i = 0; i < dms.length; i++) {
      var dm = dms[i];
      if (dm.getMetadataKey() !== key) continue;
      var loc      = dm.getLocation();
      var colRange = loc.getColumn();
      if (!colRange) continue;
      if (colRange.getSheet().getName() !== sheetName) continue;
      if (colRange.getColumn() !== col) continue;
      return dm;
    }
    return null;
  } catch (err) {
    return null;
  }
}

function findDmOnRow(sheetName, row, key) {
  try {
    var dms = getDmCache();
    for (var i = 0; i < dms.length; i++) {
      var dm = dms[i];
      if (dm.getMetadataKey() !== key) continue;
      var loc      = dm.getLocation();
      var rowRange = loc.getRow();
      if (!rowRange) continue;
      if (rowRange.getSheet().getName() !== sheetName) continue;
      if (rowRange.getRow() !== row) continue;
      return dm;
    }
    return null;
  } catch (err) {
    return null;
  }
}

function findDmOnSheet(sheetName, key) {
  try {
    var dms = getDmCache();
    for (var i = 0; i < dms.length; i++) {
      var dm = dms[i];
      if (dm.getMetadataKey() !== key) continue;
      var loc     = dm.getLocation();
      var dmSheet = loc.getSheet();
      if (!dmSheet) continue;
      if (dmSheet.getName() !== sheetName) continue;
      return dm;
    }
    return null;
  } catch (err) {
    return null;
  }
}

function getDmValue(sheetName, col, key) {
  var dm = findDmOnColumn(sheetName, col, key);
  return dm ? dm.getMetadataValue() : null;
}

function validateByType(dataType, value, sheetName, col) {
  switch (dataType) {
    case 'INTEGER':
    case 'DOUBLE': {
      var num = Number(String(value).replace(',', '.'));
      if (Number.isNaN(num)) return false;
      var minRaw = getDmValue(sheetName, col, KEY_MIN);
      var maxRaw = getDmValue(sheetName, col, KEY_MAX);
      var min    = minRaw != null ? parseFloat(minRaw) : NaN;
      var max    = maxRaw != null ? parseFloat(maxRaw) : NaN;
      if (!Number.isNaN(min) && num < min) return false;
      if (!Number.isNaN(max) && num > max) return false;
      return true;
    }
    case 'BOOLEAN':
      return ['TRUE', 'FALSE', 'true', 'false', true, false,
              'Да', 'Нет', 'да', 'нет', 'Yes', 'No', 'yes', 'no',
              'Зачтено', 'Не зачтено', 'зачтено', 'не зачтено'].indexOf(value) !== -1;
    case 'ENUM': {
      var raw = getDmValue(sheetName, col, KEY_OPTIONS);
      if (!raw) return true;
      try {
        var options = JSON.parse(raw);
        return options.some(function(o) {
          return o.value === String(value) || o.label === String(value);
        });
      } catch (e) {
        return true;
      }
    }
    default:
      return true;
  }
}
