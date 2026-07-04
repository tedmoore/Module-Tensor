WaveSetLooper : MT_Module {
	classvar oscfunc, dict;
	var synth, cb, ibuf, wsbuf;

	*initClass {
		StartUp.defer {

			dict = Dictionary.new;

			oscfunc = OSCFunc({
				arg msg;
				if(dict[msg[2]].notNil){
					dict[msg[2]].waveSetCopy;
				};
			},"/CM_WaveSetLooper_recstop");

			SynthDef(\CM_WaveSetLooper,{
				arg inbus, outbus, cb, ibuf, wsbuf,replyID, gate = 1, pauseGate = 1;
				var rec = 0, rate = 1, n = 3;
				var duration, in, trig, phs, time, playDuration,env, loop;

				# rec, rate, n = In.kr(cb,3);

				duration = Latch.kr(Timer.kr(Changed.kr(rec)),1-rec);

				SendReply.kr(1 - rec,"/CM_WaveSetLooper_recstop",replyID:replyID);

				in = In.ar(inbus,ModuleTensor.numChannelsPerBus);
				in = in * EnvGen.kr(Env.dadsr(0.03,0.03,0,1,0.03,1,\lin),rec);

				rec = DelayN.kr(rec,0.03,0.03);

				// [in[0],in[1],rec,rate,duration,n].poll;

				RecordBuf.ar(in,ibuf,run:rec,loop:rec,trigger:rec);

				trig = Impulse.kr((duration/rate).reciprocal);
				phs = Phasor.ar(trig,rate,0,SampleRate.ir*duration*n);
				time = (phs / rate) / SampleRate.ir;
				playDuration = (duration / rate) * n;
				env = Select.ar(time < 0.03,[
					K2A.ar(1.0),
					time.linlin(0,0.03,0,1)
				]);
				env = Select.ar(time >= (playDuration - 0.03),[
					env,
					time.linlin(playDuration - 0.03,playDuration,1,0),
				]);
				loop = BufRd.ar(ModuleTensor.numChannelsPerBus,wsbuf,phs,1,4) * env;
				loop = loop * PauseFreeGate(gate,pauseGate);
				Out.ar(outbus,loop);
			}).add;
		}
	}

	waveSetCopy {
		var n = rrand(2,5);
		ibuf.waveSetCopyTo(wsbuf,n);
		cb.setAt(2,n);
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var replyID = UniqueID.next;

		dict[replyID] = this;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,3);
		ibuf = Buffer.alloc(target.server,target.server.sampleRate * 8,ModuleTensor.numChannelsPerBus);
		wsbuf = Buffer.alloc(target.server,ibuf.numFrames * 5,ibuf.numChannels);

		synth = Synth(\CM_WaveSetLooper,[
			\inbus,inBus_,\outbus,outBus_,\cb,cb,\ibuf,ibuf,\wsbuf,wsbuf,\replyID,replyID
		],target);

		MT_Toggle(
			parent: this,
			identifier: \rec,
			states: [["Not Recording"],["Recording",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		MT_Slider(
			parent: this,
			label: \rate,
			controlSpec: ControlSpec(0.05,3,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		MT_Button(
			parent: this,
			identifier: \randomRate,
			state: ["Random Rate"],
			action: {
				saveItems[\rate].valueAction_(saveItems[\rate].controlSpec.map(rrand(0.0,1.0)),StateSaver.active);
			}
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		cb.free;
		ibuf.free;
		wsbuf.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}