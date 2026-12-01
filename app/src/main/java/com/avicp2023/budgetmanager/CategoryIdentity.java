package com.avicp2023.budgetmanager;

/** Stable identity for a category across edits to its display name or icon. */
public final class CategoryIdentity {
    private CategoryIdentity() { }
    public static String key(long categoryId,String name,String icon) {
        if(categoryId>0) return "id:"+categoryId;
        return "name:"+(name==null?"":name)+"::"+(icon==null?"":icon);
    }
}
