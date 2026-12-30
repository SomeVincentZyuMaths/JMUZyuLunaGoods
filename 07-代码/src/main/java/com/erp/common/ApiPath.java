package com.erp.common;

import java.lang.annotation.*;

// RTM: NFR-06
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface ApiPath { String value(); }
