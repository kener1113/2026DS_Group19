package tw.edu.nccu.memedetective.eval;

/**
 * 一個固定測試案例。
 *
 * @param id     案例代號（也是存檔資料夾名稱）
 * @param query  使用者會輸入的描述
 * @param target 「指定版本」的文字定義，人工標記時依此判斷 EXACT
 */
public record EvalCase(String id, String query, String target) {}
