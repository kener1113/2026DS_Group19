package tw.edu.nccu.memedetective.eval;

/**
 * 人工標記。EXACT = 使用者指定的那一版；TEMPLATE = 同一個梗圖模板但文字或畫面不同；
 * 未標記的候選視為 NO（不相關）。
 */
public enum Label { EXACT, TEMPLATE, NO }
