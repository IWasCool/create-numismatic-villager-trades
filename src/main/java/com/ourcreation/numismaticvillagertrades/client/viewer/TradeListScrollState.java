package com.ourcreation.numismaticvillagertrades.client.viewer;

public final class TradeListScrollState {
    private final int totalRows;
    private final int visibleRows;
    private double offset;

    public TradeListScrollState(int totalRows, int visibleRows) {
        this.totalRows = totalRows;
        this.visibleRows = visibleRows;
    }

    public int firstRow() {
        return (int) Math.round(offset);
    }

    public int endRow() {
        return Math.min(firstRow() + visibleRows, totalRows);
    }

    public boolean hasOverflow() {
        return totalRows > visibleRows;
    }

    public double fraction() {
        return hasOverflow() ? offset / (totalRows - visibleRows) : 0;
    }

    public void scroll(double wheelDelta) {
        setOffset(offset - wheelDelta);
    }

    public void scrollToFraction(double fraction) {
        setOffset(fraction * Math.max(0, totalRows - visibleRows));
    }

    public void reveal(int row) {
        setOffset(row);
    }

    private void setOffset(double offset) {
        this.offset = Math.max(0, Math.min(offset, Math.max(0, totalRows - visibleRows)));
    }
}
