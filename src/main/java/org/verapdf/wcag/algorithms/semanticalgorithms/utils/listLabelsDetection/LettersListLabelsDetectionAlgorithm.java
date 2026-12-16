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
package org.verapdf.wcag.algorithms.semanticalgorithms.utils.listLabelsDetection;

import org.verapdf.wcag.algorithms.entities.enums.SemanticType;
import org.verapdf.wcag.algorithms.entities.lists.ListInterval;
import org.verapdf.wcag.algorithms.entities.lists.info.ListItemTextInfo;

import java.util.*;
import java.util.regex.Pattern;

public abstract class LettersListLabelsDetectionAlgorithm extends ListLabelsDetectionAlgorithm {

    public LettersListLabelsDetectionAlgorithm() {
        super();
    }
    public LettersListLabelsDetectionAlgorithm(int increment) {
        super(increment);
    }

    @Override
    public boolean isListLabels(List<String> labels, int commonStartLength, int commonEndLength) {
        if (!getRegexPattern().matcher(labels.get(0).substring(commonStartLength, labels.get(0).length() - commonEndLength)).matches()) {
            return false;
        }
        boolean isUpperCase;
        int startLength = getNotRegexStartLength(labels.get(0), commonStartLength);
        int endLength = getNotRegexEndLength(labels.get(0), commonEndLength);
        String substring = labels.get(0).substring(startLength, labels.get(0).length() - endLength);
        if (getLowerCaseRegexPattern().matcher(substring).matches()) {
            isUpperCase = false;
        } else if (getUpperCaseRegexPattern().matcher(substring).matches()) {
            isUpperCase = true;
        } else {
            return false;
        }
        Integer number = getNumberFromString(substring);
        if (number == null) {
            return false;
        }
        if (!substring.equalsIgnoreCase(getStringFromNumber(number))) {
            return false;
        }
        for (int i = 1; i < labels.size(); i++) {
            substring = labels.get(i).substring(startLength, labels.get(i).length() - endLength);
            if ((!getLowerCaseRegexPattern().matcher(substring).matches() || isUpperCase) &&
                    (!getUpperCaseRegexPattern().matcher(substring).matches() || !isUpperCase)) {
                return false;
            }
            Integer nextNumber = getNumberFromString(substring);
            if (nextNumber == null) {
                return false;
            }
            if (!substring.equalsIgnoreCase(getStringFromNumber(nextNumber)) || !nextNumber.equals(number + getIncrement())) {
                return false;
            }
            number += getIncrement();
        }
        return true;
    }

    @Override
    public Set<ListInterval> getItemsIntervals(List<ListItemTextInfo> itemsInfo) {
        Set<ListInterval> listIntervals = new HashSet<>();
        Integer number = null;
        int start = 0;
        String prefix = null;
        boolean isUpperCase = false;
        ListInterval interval = new ListInterval();
        for (int i = 0; i < itemsInfo.size(); i++) {
            ListItemTextInfo itemInfo = itemsInfo.get(i);
            String item = itemInfo.getListItem();
            if (number != null) {
                number += getIncrement();
                String s = getStringFromNumber(number);
                if (s == null || !item.toUpperCase(Locale.ROOT).startsWith(s, start) || !item.startsWith(prefix) ||
                    isCharMatchRegex(item, start + s.length()) || isBadItem(itemInfo, item, s, start) ||
                    ((!getLowerCaseRegexPattern().matcher(item.substring(start, start + s.length())).matches() || isUpperCase) &&
                     (!getUpperCaseRegexPattern().matcher(item.substring(start, start + s.length())).matches() || !isUpperCase))) {
                    if (SemanticType.LIST == itemInfo.getSemanticType()) {
                        interval.getListsIndexes().add(itemInfo.getIndex());
                        number -= getIncrement();
                        continue;
                    }
                    if (interval.getNumberOfListItems() > 1) {
                        interval.setNumberingStyle(getNumberingStyle(isUpperCase));
                        listIntervals.add(interval);
                    }
                    number = null;
                } else {
                    ListItemTextInfo newItemInfo = new ListItemTextInfo(itemInfo);
                    newItemInfo.setPrefix(prefix);
                    newItemInfo.setNumberedPart(item.substring(start, start + s.length()));
                    interval.getListItemsInfos().add(newItemInfo);
                }
            }
            if (number == null && i != itemsInfo.size() - 1) {
                int commonLength = getCommonStartLength(item, itemsInfo.get(i + 1).getListItem());
                start = getNotRegexStartLength(item, commonLength);
                prefix = item.substring(0, start);
                String substring = item.substring(start);
                int regexStartLength = getRegexStartLength(substring);
                String suffix = substring.substring(regexStartLength);
                if (!checkPrefixAndSuffix(prefix, suffix)) {
                    continue;
                }
                substring = substring.substring(0, regexStartLength);
                if (getLowerCaseRegexPattern().matcher(substring).matches()) {
                    isUpperCase = false;
                } else if (getUpperCaseRegexPattern().matcher(substring).matches()) {
                    isUpperCase = true;
                } else {
                    continue;
                }
                number = getNumberFromString(substring);
                if (number == null) {
                    continue;
                }
                if (isBadItem(itemInfo, item, substring, start)) {
                    continue;
                }
                //only Roman???
                if (getStringFromNumber(number) == null || !substring.toUpperCase(Locale.ROOT).startsWith(getStringFromNumber(number))) {
                    number = null;
                    continue;
                }
                interval = new ListInterval();
                ListItemTextInfo newItemInfo = new ListItemTextInfo(itemInfo);
                newItemInfo.setPrefix(prefix);
                newItemInfo.setNumberedPart(substring);
                interval.getListItemsInfos().add(newItemInfo);
            }
        }
        if (number != null && interval.getNumberOfListItems() > 1) {
            interval.setNumberingStyle(getNumberingStyle(isUpperCase));
            listIntervals.add(interval);
        }
        return listIntervals;
    }

    private boolean isBadItem(ListItemTextInfo listItem, String item, String s, int start) {
        return item.length() == start + s.length() && listItem.hasOneLine();
    }

    protected abstract Pattern getLowerCaseRegexPattern();

    protected List<Character> getLetters() {
        return null;
    }

    protected abstract Pattern getUpperCaseRegexPattern();

    protected boolean isCharMatchRegex(String s, int index) {
        return isCharMatchRegex(s, index, getRegexPattern());
    }

    private static boolean isCharMatchRegex(String s, int index, Pattern regex) {
        if (s.length() <= index) {
            return false;
        }
        return regex.matcher(s.substring(index, index + 1)).matches();
    }

    @Override
    protected String getStringFromNumber(Integer number) {
        return getLettersFromNumber(number);
    }

    @Override
    protected Integer getNumberFromString(String string) {
        return getNumberFromLetters(string);
    }

    private String getLettersFromNumber(int integer) {
        integer--;
        if (integer < getLetters().size()) {
            return getLetters().get(integer).toString();
        }
        return null;
    }

    private Integer getNumberFromLetters(String s) {
        if (s.length() != 1) {
            return null;
        }
        int num = getLetters().indexOf(s.charAt(0));
        if (num < 0) {
            return null;
        }
        return num + 1;
    }
}
