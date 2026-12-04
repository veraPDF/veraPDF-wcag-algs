/*
 * This file is part of veraPDF wcag algorithms, a module of the veraPDF project.
 * Copyright (c) 2015-2026, veraPDF Consortium <info@verapdf.org>
 * All rights reserved.
 *
 * veraPDF wcag algorithms is free software: you can redistribute it and/or modify
 * it under the terms of either:
 *
 * The GNU General public license GPLv3+.
 * You should have received a copy of the GNU General Public License
 * along with veraPDF wcag algorithms as the LICENSE.GPL file in the root of the source
 * tree.  If not, see http://www.gnu.org/licenses/ or
 * https://www.gnu.org/licenses/gpl-3.0.en.html.
 *
 * The Mozilla Public License MPLv2+.
 * You should have received a copy of the Mozilla Public License along with
 * veraPDF wcag algorithms as the LICENSE.MPL file in the root of the source tree.
 * If a copy of the MPL was not distributed with this file, you can obtain one at
 * http://mozilla.org/MPL/2.0/.
 */
package org.verapdf.wcag.algorithms.semanticalgorithms.utils;

import org.verapdf.wcag.algorithms.entities.INode;
import org.verapdf.wcag.algorithms.entities.SemanticList;
import org.verapdf.wcag.algorithms.entities.SemanticTextNode;
import org.verapdf.wcag.algorithms.entities.content.InfoChunk;
import org.verapdf.wcag.algorithms.entities.enums.SemanticType;
import org.verapdf.wcag.algorithms.entities.geometry.BoundingBox;
import org.verapdf.wcag.algorithms.entities.lists.ListInterval;
import org.verapdf.wcag.algorithms.entities.lists.ListIntervalsCollection;
import org.verapdf.wcag.algorithms.entities.lists.info.ListItemInfo;
import org.verapdf.wcag.algorithms.entities.maps.AccumulatedNodeMapper;
import org.verapdf.wcag.algorithms.entities.tables.Table;
import org.verapdf.wcag.algorithms.entities.tables.TableCell;
import org.verapdf.wcag.algorithms.entities.tables.TableRow;
import org.verapdf.wcag.algorithms.entities.tables.TableToken;
import org.verapdf.wcag.algorithms.semanticalgorithms.containers.StaticContainers;
import org.verapdf.wcag.algorithms.semanticalgorithms.utils.listLabelsDetection.NumberingStyleNames;

import java.util.*;

import static org.verapdf.wcag.algorithms.semanticalgorithms.utils.TableUtils.TABLE_PROBABILITY_THRESHOLD;

public class ListUtils {

	public static final double LIST_LABEL_HEIGHT_EPSILON = 2.5;
	public static final double ONE_COLUMN_EPSILON = 0.33;

	private static final Set<SemanticType> listSemanticTypes = new HashSet<>(Arrays.asList(
			SemanticType.LIST, SemanticType.LIST_ITEM,
			SemanticType.LIST_LABEL, SemanticType.LIST_BODY));
	private static final Set<String> orderedListNumberingStyles = new HashSet<>(Arrays.asList(
			NumberingStyleNames.ORDERED,
			NumberingStyleNames.ENGLISH_LETTERS,
			NumberingStyleNames.ENGLISH_LETTERS_UPPER_CASE,
			NumberingStyleNames.ENGLISH_LETTERS_LOWER_CASE,
			NumberingStyleNames.ROMAN_NUMBERS,
			NumberingStyleNames.ROMAN_NUMBERS_UPPER_CASE,
			NumberingStyleNames.ROMAN_NUMBERS_LOWER_CASE,
			NumberingStyleNames.KOREAN_LETTERS,
			NumberingStyleNames.ARABIC_NUMBERS,
			NumberingStyleNames.CIRCLED_ARABIC_NUMBERS));

	public static boolean isDetectedListNode(INode node) {
		return listSemanticTypes.contains(node.getSemanticType());
	}

	public static boolean isInitialListNode(INode node) {
		return listSemanticTypes.contains(node.getInitialSemanticType());
	}

	public static boolean isOrderedList(INode node) {
		if (node == null) {
			return false;
		}
		INode listNode = node;
		if (!(listNode instanceof SemanticList)) {
			AccumulatedNodeMapper mapper = StaticContainers.getAccumulatedNodeMapper();
			if (mapper == null) {
				return false;
			}
			listNode = mapper.get(node);
		}
		if (!(listNode instanceof SemanticList)) {
			return false;
		}
		ListInterval listInterval = ((SemanticList) listNode).getListInterval();
		return listInterval != null && orderedListNumberingStyles.contains(listInterval.getNumberingStyle());
	}

	public static boolean isList(Table table) {
		List<String> textLabels = new ArrayList<>(table.getRows().size());
		List<BoundingBox> imageLabels = new ArrayList<>(table.getRows().size());
		for (TableRow row : table.getRows()) {
			List<TableCell> cells = row.getCells();
			if (cells.size() != 2) {
				return false;
			}
			TableCell cell = cells.get(0);
			if (cell.isTextCell()) {
				textLabels.add(cell.getString());
			} else if (cell.getContent().size() == 1 && cell.getContent().get(0).getType() == TableToken.TableTokenType.IMAGE) {
				imageLabels.add(cell.getContent().get(0).getBoundingBox());
			} else {
				return false;
			}
		}
		if (!imageLabels.isEmpty() && !textLabels.isEmpty()) {
			return false;
		}
		return imageLabels.isEmpty() ? ListLabelsUtils.isListLabels(textLabels, 1) : isListImageLabels(imageLabels);
	}

	public static boolean isListImageLabels(List<BoundingBox> listLabels) {
		if (listLabels.size() < 2) {
			return false;
		}
		BoundingBox firstLabel = listLabels.get(0);
		double firstLabelHeight = firstLabel.getHeight();
		for (int i = 1; i < listLabels.size(); i++) {
			if (!NodeUtils.areCloseNumbers(listLabels.get(i).getLeftX(), listLabels.get(0).getLeftX()) ||
			    !NodeUtils.areCloseNumbers(listLabels.get(i).getRightX(), listLabels.get(0).getRightX()) ||
			    !NodeUtils.areCloseNumbers(listLabels.get(i).getHeight(), firstLabelHeight)) {
				return false;
			}
		}
		return true;
	}

	public static void updateTreeWithRecognizedLists(INode node, Set<ListInterval> listIntervals) {
		for (ListInterval listInterval : listIntervals) {
			updateTreeWithRecognizedList(node, listInterval);
		}
	}

	public static void updateTreeWithRecognizedList(INode node, ListInterval listInterval) {
		Long listId = StaticContainers.getNextID();
		List<INode> children = node.getChildren();
		for (ListItemInfo info : listInterval.getListItemsInfos()) {
			INode child = children.get(info.getIndex());
			if (child.getSemanticType() != SemanticType.TABLE_OF_CONTENT_ITEM &&
					child.getSemanticType() != SemanticType.TABLE_OF_CONTENT)
				updateTreeWithRecognizedListItem(child, listId);
		}
		if (node.getRecognizedStructureId() == null) {
			double probability = ((double) (listInterval.getNumberOfListItemsAndLists())) / node.getChildren().size();
			if (probability >= TABLE_PROBABILITY_THRESHOLD) {
				INode accumulatedNode = StaticContainers.getAccumulatedNodeMapper().get(node);
				StaticContainers.getAccumulatedNodeMapper().updateNode(node,
						new SemanticList((SemanticTextNode)accumulatedNode, listInterval), probability, SemanticType.LIST);
				node.setRecognizedStructureId(listId);
			}
		}
	}

	public static void updateTreeWithRecognizedListItem(INode item, Long listId) {
		item.setSemanticType(SemanticType.LIST_ITEM);
		item.setCorrectSemanticScore(1.0);
		item.setRecognizedStructureId(listId);
		List<INode> children = item.getChildren();
		if (children.size() == 1) {
			INode child = children.get(0);
			child.setSemanticType(SemanticType.LIST_BODY);
			child.setCorrectSemanticScore(1.0);
			child.setRecognizedStructureId(listId);
		} else if (children.size() > 1) {
			INode child = children.get(0);
			child.setSemanticType(SemanticType.LIST_LABEL);
			child.setRecognizedStructureId(listId);
			for (int i = 1; i < children.size(); i++) {
				child = children.get(i);
				child.setSemanticType(SemanticType.LIST_BODY);
				child.setCorrectSemanticScore(1.0);
				child.setRecognizedStructureId(listId);
			}
		}
	}

	public static Set<ListInterval> getChildrenListIntervals(Set<ListInterval> listIntervals, List<INode> children) {
		ListIntervalsCollection listIntervalsCollection = new ListIntervalsCollection();
		for (ListInterval listInterval : listIntervals) {
			checkChildrenListInterval(listIntervalsCollection, listInterval, children);
		}
		return listIntervalsCollection.getSet();
	}

	public static void checkChildrenListInterval(ListIntervalsCollection listIntervalsCollection,
												 ListInterval listInterval, List<INode> children) {
		List<ListItemInfo> listItemInfos = new ArrayList<>();
		listItemInfos.add(listInterval.getListItemsInfos().get(0));
		INode accumulatedChild = StaticContainers.getAccumulatedNodeMapper().get(children.get(listInterval.getListItemsStart()));
		double right = accumulatedChild.getRightX();
		int lastChildNumberOfColumns;
		int numberOfColumns = getInitialListColumnsNumber(accumulatedChild);
		ListItemInfo previousItemInfo = listInterval.getListItemsInfos().get(0);
		for (ListItemInfo info : listInterval.getListItemsInfos().subList(1, listInterval.getNumberOfListItems())) {
			lastChildNumberOfColumns = 0;
			if (accumulatedChild instanceof SemanticTextNode) {
				SemanticTextNode textNode = (SemanticTextNode)accumulatedChild;
				if (textNode.getColumnsNumber() > 1) {
					right = textNode.getPenultColumn().getRightX();
				}
				lastChildNumberOfColumns = Math.max(textNode.getColumnsNumber() - 2, 0);
			}
			InfoChunk line1 = previousItemInfo.getListItemValue();
			InfoChunk line2 = info.getListItemValue();
			accumulatedChild = StaticContainers.getAccumulatedNodeMapper().get(children.get(info.getIndex()));
			if (line1.getPageNumber() + 1 < line2.getPageNumber() ||
					isContainsHeading(children.get(previousItemInfo.getIndex())) ||
					children.get(previousItemInfo.getIndex()).getInitialSemanticType() == SemanticType.NOTE) {
				updateListIntervalCollection(listIntervalsCollection, listInterval, listItemInfos, numberOfColumns);
				right = -Double.MAX_VALUE;
				numberOfColumns = getInitialListColumnsNumber(accumulatedChild);
				listItemInfos = new ArrayList<>();
				listItemInfos.add(info);
				previousItemInfo = info;
				continue;
			}
			if (Objects.equals(line1.getPageNumber(), line2.getPageNumber())) {
				if (!isOneColumn(line1, line2) && right >= accumulatedChild.getLeftX()) {
					updateListIntervalCollection(listIntervalsCollection, listInterval, listItemInfos, numberOfColumns);

					right = -Double.MAX_VALUE;
					numberOfColumns = getInitialListColumnsNumber(accumulatedChild);
					listItemInfos = new ArrayList<>();
				}
				if (!isOneColumn(line1, line2)) {
					if (StaticContainers.isDataLoader()) {
						updateListIntervalCollection(listIntervalsCollection, listInterval, listItemInfos, numberOfColumns);
						right = -Double.MAX_VALUE;
						numberOfColumns = getInitialListColumnsNumber(accumulatedChild);
						listItemInfos = new ArrayList<>();
						listItemInfos.add(info);
						previousItemInfo = info;
						continue;
					} else {
						numberOfColumns += lastChildNumberOfColumns + 1;
					}
				} else {
                    if (StaticContainers.isDataLoader() && line2.getTopY() > line1.getTopY()) {
                        updateListIntervalCollection(listIntervalsCollection, listInterval, listItemInfos, numberOfColumns);
                        right = -Double.MAX_VALUE;
                        numberOfColumns = getInitialListColumnsNumber(accumulatedChild);
                        listItemInfos = new ArrayList<>();
                        listItemInfos.add(info);
                        previousItemInfo = info;
                        continue;
                    }
                }
				listItemInfos.add(info);
				right = Math.max(right, accumulatedChild.getRightX());
			} else {
				if (StaticContainers.isDataLoader()) {
					updateListIntervalCollection(listIntervalsCollection, listInterval, listItemInfos, numberOfColumns);
					right = -Double.MAX_VALUE;
					numberOfColumns = getInitialListColumnsNumber(accumulatedChild);
					listItemInfos = new ArrayList<>();
				} else {
					numberOfColumns++;
					right = accumulatedChild.getRightX();
				}
				listItemInfos.add(info);
			}
			previousItemInfo = info;
		}
		updateListIntervalCollection(listIntervalsCollection, listInterval, listItemInfos, numberOfColumns);
	}

	private static boolean isContainsHeading(INode node) {
		INode currentNode = node;
		while (currentNode.getPageNumber() != null) {
			if (HeadingUtils.isDetectedHeadingNode(currentNode) && currentNode.getCorrectSemanticScore() != null &&
					currentNode.getCorrectSemanticScore() >= NodeUtils.MIN_GOOD_HEADING_PROBABILITY) {
				return true;
			}
			if (currentNode.getChildren().isEmpty()) {
				return false;
			}
			for (INode child : currentNode.getChildren()) {
				if (child.getPageNumber() != null) {
					currentNode = child;
					break;
				}
			}
		}
		return false;
	}

	private static void updateListIntervalCollection(ListIntervalsCollection listIntervalsCollection, ListInterval listInterval,
	                                                 List<ListItemInfo> listItemsInfos, int numberOfColumns) {
		if (listItemsInfos.size() > 1) {
			ListInterval newListInterval = new ListInterval(listItemsInfos, listInterval
					.getListsIndexesContainedInListItemsIndexes(listItemsInfos), numberOfColumns);
			newListInterval.setNumberingStyle(listInterval.getNumberingStyle());
			listIntervalsCollection.put(newListInterval);
		}
	}

	private static int getInitialListColumnsNumber(INode node) {
		return (node instanceof SemanticTextNode) ? Math.max(((SemanticTextNode)node).getColumnsNumber() - 1, 1) : 1;
	}

	private static boolean isOneColumn(InfoChunk line1, InfoChunk line2) {
		return NodeUtils.areCloseNumbers(line1.getLeftX(), line2.getLeftX(), ONE_COLUMN_EPSILON * line1.getBoundingBox().getHeight());
	}
}
