package tw.edu.nccu.memedetective.eval;

/**
 * 人工標記。EXACT = 使用者指定的那一版；TEMPLATE = 同一個梗圖模板但文字或畫面不同；
 * NO = 確認不相關；UNKNOWN = 圖片未確認。
 */
public enum Label { EXACT, TEMPLATE, NO, UNKNOWN }
