package com.negd.umangwebview.data.api;
import static com.negd.umangwebview.utils.AppConstants.JEEVAN_PRAMAAN_BIOMETRIC_LIST_API_ENDPOINT;
import static com.negd.umangwebview.utils.AppConstants.LOGOUT_API_ENDPOINT;

import com.negd.umangwebview.data.model.biomodel.DeviceListResponse;
import com.negd.umangwebview.data.model.biomodel.RdDeviceRequest;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.Headers;
import retrofit2.http.POST;

public  interface APIInterface {
    @POST(JEEVAN_PRAMAAN_BIOMETRIC_LIST_API_ENDPOINT)
    Call<String> getDeviceList(@Header("X-REQUEST-VALUE") String requestValue,
                               @Body String deviceRequest);

    @POST(LOGOUT_API_ENDPOINT)
    Call<String> logoutUser(@Header("X-REQUEST-VALUE") String requestValue, @Body String requestBody);

}
