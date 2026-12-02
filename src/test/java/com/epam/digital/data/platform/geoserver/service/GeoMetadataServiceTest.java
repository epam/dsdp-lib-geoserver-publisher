/*
 * Copyright 2023 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.geoserver.service;


import com.epam.digital.data.platform.geoserver.repository.GeoMetadataRepository;
import com.epam.digital.data.platform.geoserver.utils.TableUtils;
import java.util.List;
import net.bytebuddy.utility.RandomString;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import schemacrawler.schema.Catalog;
import schemacrawler.schema.Column;
import schemacrawler.schema.ColumnDataType;
import schemacrawler.schema.Table;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GeoMetadataServiceTest {

  private GeoMetadataService service;

  @Mock
  GeoMetadataRepository repository;

  @Mock
  Catalog catalog;
  @Mock
  Table table;
  @Mock
  Table targetTable;
  @Mock
  Column column;
  @Mock
  ColumnDataType columnDataType;

  @BeforeEach
  void init() {
    service = new GeoMetadataService(repository, catalog);
  }

  @Test
  void shouldSaveMetadataSuccess() {
    var tableNameForPk = RandomString.make() + "_v";
    var pk = RandomString.make();
    final List<Table> tableList = List.of(table);

    when(column.getName()).thenReturn(pk);
    when(repository.getTableNameLinkedWithSC(tableNameForPk, pk))
        .thenReturn(tableNameForPk);
    when(catalog.getTables()).thenReturn(tableList);
    when(table.getName()).thenReturn(tableNameForPk);
    when(column.isPartOfPrimaryKey()).thenReturn(true);
    when(table.getColumns()).thenReturn(List.of(column));
    when(column.getColumnDataType()).thenReturn(columnDataType);
    when(columnDataType.getName()).thenReturn(TableUtils.GEOMETRY_TYPE);

    service.processMetadata();

    verify(repository).saveMetadata(tableNameForPk, pk);
  }

  @Test
  void shouldSaveMetadataWithNullPkWhenTargetTableColumnsAreNull() {
    var viewName = RandomString.make() + "_v";
    var targetTableName = RandomString.make();
    var pk = RandomString.make();

    when(table.getName()).thenReturn(viewName);
    when(table.getColumns()).thenReturn(List.of(column));
    when(column.getColumnDataType()).thenReturn(columnDataType);
    when(columnDataType.getName()).thenReturn(TableUtils.GEOMETRY_TYPE);
    when(column.getName()).thenReturn(pk);

    when(targetTable.getName()).thenReturn(targetTableName);
    when(targetTable.getColumns()).thenReturn(null);

    when(catalog.getTables()).thenReturn(List.of(table, targetTable));

    when(repository.getTableNameLinkedWithSC(viewName, pk))
      .thenReturn(targetTableName);

    service.processMetadata();

    verify(repository).saveMetadata(viewName, null);
  }

  @Test
  void shouldSaveMetadataFailTableNotFound() {
    var tableName = RandomString.make();
    var pk = RandomString.make();
    final List<Table> tableList = List.of();

    when(catalog.getTables()).thenReturn(tableList);

    service.processMetadata();

    verify(repository, never()).saveMetadata(tableName, pk);
  }

}
