/*
 * Copyright (C) 2009 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.internal.telephony.uicc;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.telephony.Rlog;
import android.util.Xml;

import com.android.internal.util.XmlUtils;
import android.content.res.Resources;
import android.os.SystemProperties;


public class SpnOverride {
    private HashMap<String, String> mCarrierSpnMap;
    private Context mContext;


    static final String LOG_TAG = "SpnOverride";
    static final String PARTNER_SPN_OVERRIDE_PATH ="etc/spn-conf.xml";
    static final String mPlatformCarrierConfigPackage ="com.fp.customercarrierconfig";


    public SpnOverride (Context context) {
        mCarrierSpnMap = new HashMap<String, String>();
        mContext = context;
        loadSpnOverrides();
    }

    public Context getContext() {
        return mContext;
    }

    public boolean containsCarrier(String carrier) {
        return mCarrierSpnMap.containsKey(carrier);
    }

    public String getSpn(String carrier) {
        Rlog.d(LOG_TAG, "getSpn carrier="+carrier);
        return mCarrierSpnMap.get(carrier);
    }

    private XmlPullParser getSpnConfFromCarrierConfig() {
        if(!useCustomerCarrierConfig()){
            return null;
        }
        try {
            PackageManager manager = getContext().getPackageManager();
            Resources resources = manager.getResourcesForApplication(mPlatformCarrierConfigPackage);
            int resId = resources.getIdentifier("spn-conf", "xml", mPlatformCarrierConfigPackage);
            return resources.getXml(resId);
        } catch (Exception e) {
            Rlog.e(LOG_TAG,"Got SQLException while loading apns." + e);
        }

        return null;
    }

    private boolean useCustomerCarrierConfig(){
        try {
            PackageManager manager = getContext().getPackageManager();
            manager.getPackageInfo(mPlatformCarrierConfigPackage, 0);
            return !isFP5();
        } catch (PackageManager.NameNotFoundException e) {
            Rlog.e(LOG_TAG,"No existed" + mPlatformCarrierConfigPackage + ".");
            return false;
        }
    }

    private boolean isFP5(){
        String fingerprint = SystemProperties.get("ro.build.fingerprint" , "");
        Rlog.i(LOG_TAG, "Build product's fingerprint= " + fingerprint + ".");
        return fingerprint.contains("FP5");
    }

    private void loadSpnOverrides() {
        XmlPullParser parser = getSpnConfFromCarrierConfig();
        FileReader spnReader = null;
        if (parser == null) {
            Rlog.d(LOG_TAG,"load spn-conf from image");
            File spnFile = new File(Environment.getSystemExtDirectory(),
                    PARTNER_SPN_OVERRIDE_PATH);
            File oemSpnFile = new File(Environment.getVendorDirectory(),
                    PARTNER_SPN_OVERRIDE_PATH);

            if (oemSpnFile.exists()) {
                // OEM image exist SPN xml, get the timestamp from OEM & System image for comparison.
                long oemSpnTime = oemSpnFile.lastModified();
                long sysSpnTime = spnFile.lastModified();
                Rlog.d(LOG_TAG, "SPN Timestamp: oemTime = " + oemSpnTime + " sysTime = " + sysSpnTime);

                // To get the newer version of SPN from OEM image
                if (oemSpnTime > sysSpnTime) {
                    Rlog.d(LOG_TAG, "SPN in OEM image is newer than System image");
                    spnFile = oemSpnFile;
                }
            } else {
                // No SPN in OEM image, so load it from system image.
                Rlog.d(LOG_TAG, "No SPN in OEM image = " + oemSpnFile.getPath() +
                    " Load SPN from system image");
            }
            try {
                spnReader = new FileReader(spnFile);
                parser= Xml.newPullParser();
                parser.setInput(spnReader);
            } catch (FileNotFoundException e) {
                Rlog.w(LOG_TAG, "Can not open " + spnFile.getAbsolutePath());
                return;
            } catch (XmlPullParserException e) {
                Rlog.w(LOG_TAG, "Exception in spn-conf parser " + e);
            }
        } else {
            Rlog.d(LOG_TAG,"load spn-conf from CustomerCarrierConfig");
        }

        try {
            XmlUtils.beginDocument(parser, "spnOverrides");
            while (true) {
                XmlUtils.nextElement(parser);
                String name = parser.getName();
                if (!"spnOverride".equals(name)) {
                    break;
                }
                String numeric = parser.getAttributeValue(null, "numeric");
                String data    = parser.getAttributeValue(null, "spn");
                mCarrierSpnMap.put(numeric, data);
            }
            if (spnReader != null) {
                spnReader.close();
            }
        } catch (IOException e) {
            Rlog.w(LOG_TAG, "Exception in spn-conf parser " + e);
        } catch (XmlPullParserException e) {
            Rlog.w(LOG_TAG, "Exception in spn-conf parser " + e);
        }
    }

}

