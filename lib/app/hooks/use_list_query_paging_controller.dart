import 'dart:async';

import 'package:flutter_hooks/flutter_hooks.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:infinite_scroll_pagination/infinite_scroll_pagination.dart';

import '../../models/query.dart';
import '../../services/sync_service.dart';
import '../../state/settings.dart';
import '../pages/library_page.dart';
import 'use_paging_controller.dart';

PagingController<int, T> useLibraryPagingController<T>(
  WidgetRef ref, {
  required int libraryTabIndex,
  required FutureOr<List<T>> Function(ListQuery query) getItems,
}) {
  final queryProvider = libraryListQueryProvider(libraryTabIndex).select(
    (value) => value.query,
  );
  final query = useState(ref.read(queryProvider));

  final onPageRequest = useCallback(
    (int pageKey, PagingController<int, T> pagingController) =>
        _pageRequest(getItems, query.value, pageKey, pagingController),
    [query.value],
  );

  final pagingController = usePagingController<int, T>(
    firstPageKey: query.value.page.offset,
    onPageRequest: onPageRequest,
  );

  ref.listen(queryProvider, (_, next) {
    query.value = next;
    pagingController.refresh();
  });

  ref.listen(syncServiceProvider, (_, __) => pagingController.refresh());
  ref.listen(sourceIdProvider, (_, __) => pagingController.refresh());

  return pagingController;
}

PagingController<int, T> useListQueryPagingController<T>(
  WidgetRef ref, {
  required ListQuery query,
  required FutureOr<List<T>> Function(ListQuery query) getItems,
}) {
  final onPageRequest = useCallback(
    (int pageKey, PagingController<int, T> pagingController) =>
        _pageRequest(getItems, query, pageKey, pagingController),
    [query],
  );

  final pagingController = usePagingController<int, T>(
    firstPageKey: query.page.offset,
    onPageRequest: onPageRequest,
  );

  return pagingController;
}

Future<void> _pageRequest<T>(
  FutureOr<List<T>> Function(ListQuery query) getItems,
  ListQuery query,
  int pageKey,
  PagingController<int, dynamic> pagingController,
) async {
  try {
    final newItems = await getItems(query.copyWith.page(offset: pageKey));

    final alreadyHasItems = pagingController.itemList != null &&
        pagingController.itemList!.isNotEmpty;
    // refresh 不取消在途请求：同步前发出的空结果若在同步后
    // 的新结果之后返回，appendLastPage([]) 会把已显示的
    // 内容覆盖成空白（登录后空白、下拉才有的一种成因）。
    // 第一页的空结果/重复结果都不许覆盖已有内容。
    if (pageKey == 0 && alreadyHasItems) {
      return;
    }

    final isLastPage = newItems.length < query.page.limit;
    if (isLastPage) {
      pagingController.appendLastPage(newItems);
    } else {
      final nextPageKey = pageKey + newItems.length;
      pagingController.appendPage(newItems, nextPageKey);
    }
  } catch (error) {
    // 已有内容时在途旧请求的错误不许把列表打回错误/空白态。
    final hasItems = pagingController.itemList != null &&
        pagingController.itemList!.isNotEmpty;
    if (!hasItems) {
      pagingController.error = error;
    }
  }
}

