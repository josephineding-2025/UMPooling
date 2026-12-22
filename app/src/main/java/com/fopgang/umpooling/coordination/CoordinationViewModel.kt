package com.fopgang.umpooling.coordination

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import com.fopgang.umpooling.R
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class CoordinationState(val data:CoordinationData?=null,val loading:Boolean=false,val busy:Boolean=false,@StringRes val error: Int?=null)
class CoordinationViewModel(private val repository:CoordinationRepository):ViewModel() {
 private val mutable=MutableStateFlow(CoordinationState())
 val state=mutable.asStateFlow()
 fun refresh() {
  if(mutable.value.loading || mutable.value.busy) return
  viewModelScope.launch {
   mutable.update {it.copy(loading=true,error=null)}
   repository.load().fold({data->mutable.update {it.copy(data=data,loading=false)}},
    {mutable.update {it.copy(loading=false,error=R.string.trips_error_load)}})
  }
 }
 fun act(action:TripAction,id:String,onSuccess:(Int)->Unit = {}) {
  if(mutable.value.busy) return
  mutable.update {it.copy(busy=true,error=null)}
  viewModelScope.launch {
   repository.act(action,id).fold({ result ->
    mutable.update {it.copy(busy=false)}
    refresh()
    onSuccess(result)
   },{e->mutable.update {it.copy(busy=false,error=tripErrorFor(e,R.string.trips_error_update))}})
  }
 }
 fun cancelBooking(id:String) {
  if(mutable.value.busy) return
  mutable.update {it.copy(busy=true,error=null)}
  viewModelScope.launch {
   repository.cancelBooking(id).fold({
    mutable.update {it.copy(busy=false)};refresh()
   },{e->mutable.update {it.copy(busy=false,error=tripErrorFor(e,R.string.trips_error_cancel))}})
  }
 }

 fun cancelOffer(id:String) {
  if(mutable.value.busy) return
  mutable.update {it.copy(busy=true,error=null)}
  viewModelScope.launch {
   repository.cancelOffer(id).fold({
    mutable.update {it.copy(busy=false)};refresh()
   },{e->mutable.update {it.copy(busy=false,error=tripErrorFor(e,R.string.trip_error_cancel_offer))}})
  }
 }
 /** Runs a server action, then reloads. Failures become a specific message (B-23). */
 private fun run(@StringRes fallback:Int, block:suspend ()->Result<Unit>) {
  if(mutable.value.busy) return
  mutable.update {it.copy(busy=true,error=null)}
  viewModelScope.launch {
   block().fold({ mutable.update {it.copy(busy=false)}; refresh() },
    { e -> android.util.Log.w("Coordination", "Action failed", e); mutable.update {it.copy(busy=false,error=tripErrorFor(e,fallback))} })
  }
 }
 fun respondBooking(id:String,accept:Boolean,costPerSeat:Double?=null) = run(R.string.trip_error_respond) { repository.respondBooking(id,accept,costPerSeat) }
 fun offerRideForRequest(requestId:String,offerId:String) = run(R.string.trip_error_offer_request) { repository.offerRideForRequest(requestId,offerId) }
 fun respondPrice(id:String,accept:Boolean) = run(R.string.trip_error_respond) { repository.respondPrice(id,accept) }
 fun respondRideOffer(requestId:String,accept:Boolean) = run(R.string.trip_error_respond) { repository.respondRideOffer(requestId,accept) }
 fun cancelRequest(requestId:String) = run(R.string.trips_error_cancel) { repository.cancelRequest(requestId) }
 fun driverOnTheWay(offerId:String) = run(R.string.trips_error_update) { repository.driverOnTheWay(offerId) }
 fun driverArrived(bookingId:String) = run(R.string.trips_error_update) { repository.driverArrived(bookingId) }
 fun confirmPickup(bookingId:String,code:String) = run(R.string.trips_error_update) { repository.confirmPickup(bookingId,code) }
 fun dismissError() { mutable.update { it.copy(error=null) } }
}
